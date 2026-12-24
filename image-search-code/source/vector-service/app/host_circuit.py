"""取图域名的熔断与冷却：识别"源站把我们的出口 IP 判为爬虫/攻击"并按域名退避。

【为什么需要（实测背景，2026-11-01）】
dev 服务器（出口 IP 210.16.181.197）上的同步 worker，自 2026-11-01 00:01 重启后
运行 20.4 小时：processedTotal=99、failureTotal=233,699（全部是下载失败）、
vectorCompletedTotal=0，即一个新向量都没产出来。逐条核对失败 URL 后确认：
第三方图床 xcimg.szwego.com（腾讯 EdgeOne）对该出口 IP 返回

    HTTP/2 567
    server: TencentEdgeOne
    body: "本站点已启用安全防护服务以抵御在线攻击，本次访问已被限制。"

同一个 URL 从**其它出口 IP** 请求返回 200（并发 145 次全部 200），服务器访问自有存储
q.100xc.top 也正常 —— 因此这是**按 IP 的风控封锁**，不是防盗链、不是图挂了、更不是
我们代码的 bug。重试再多次也只会加深封锁。

【改动前的问题】
SyncWorker._download_with_retries 对任何异常都按"网络抖动"处理：重试 HTTP_MAX_RETRIES
次，失败后任务立刻重新入队。6 个下载线程持续打同一个已被封禁的域名，结果是把 worker
100% 的产能烧在必然失败的请求上（20 小时 23 万次 567）。

【本模块做三件事】
1. 识别：403 / 429 / 567，以及响应头 server 里带 EdgeOne 标记的，一律判定为
   "源站主动封禁"，与"网络抖动/超时"区分开；
2. 冷却：按域名做指数退避（首次 300s，连续再封翻倍，上限 1800s）。冷却期间直接抛
   HostCoolingDownError，一个请求都不发 —— 省掉必然失败的往返；
3. 恢复：任意一次成功即清零该域名的连败计数，避免正常站点被长期误伤。

冷却只影响"这个域名"，其它域名（自有存储 q.100xc.top 等）照常取图，所以不会把整个
worker 拖死。

【线程安全】
取图跑在多线程池里（IMAGE_DOWNLOAD_CONCURRENCY / SYNC_PIPELINE_DOWNLOAD_WORKERS），
状态用一把 Lock 保护；clock 可注入，便于单测用假时钟验证退避曲线。
"""

from __future__ import annotations

import threading
import time
from typing import Dict, Tuple
from urllib.parse import urlparse

#: 视为「源站主动拒绝/封禁」的 HTTP 状态码。
#: * 403：WAF 直接拒绝；
#: * 429：限流（继续打只会更难恢复）；
#: * 567：腾讯 EdgeOne 的自定义拦截码（实测 body 为「本次访问已被限制」）。
#: 三者的共同点：立刻重试没有任何收益，必须先停下来等。
BLOCKED_STATUS_CODES = frozenset({403, 429, 567})

#: 响应头 server 里出现这些标记时，即使状态码不在上面也按「被 WAF 拦截」处理。
#: 小写比较，命中任一即判定。
BLOCKED_SERVER_MARKERS = ("edgeone",)

#: 首次封禁的冷却时长（秒）。取 5 分钟：足够让对端风控计数回落，又不会让积压停滞太久。
DEFAULT_COOLDOWN_SECONDS = 300

#: 冷却时长上限（秒）。连续封禁时指数翻倍，最多到 30 分钟。
DEFAULT_COOLDOWN_MAX_SECONDS = 1800


def host_of(url: str) -> str:
    """取 URL 的小写主机名。

    输入：任意 URL（可能为空或非法）。
    输出：小写 hostname；解析失败返回空串。

    返回空串时调用方应跳过熔断判断（不做任何统计），而不是把空串当成一个域名记进
    熔断表 —— 否则所有非法 URL 会共用一个假域名、互相影响。
    """
    try:
        return (urlparse(url or "").hostname or "").lower()
    except Exception:
        return ""


class HostBlockedError(RuntimeError):
    """源站返回了封禁/限流响应：本请求已经发出去了，并且被拒绝。

    属性：
        host              该 URL 的域名（熔断粒度）
        status_code       源站返回的 HTTP 状态码（403/429/567 等）
        cooldown_seconds  本次判定后该域名的冷却时长（秒）

    调用方（worker）应当把任务退回队列并等冷却结束，而不是计入失败重试次数 ——
    源站封锁不是"这条数据有问题"，重试预算应该留给真正的数据问题（404/坏图）。
    """

    def __init__(self, host: str, status_code: int, cooldown_seconds: int) -> None:
        self.host = host
        self.status_code = int(status_code or 0)
        self.cooldown_seconds = max(1, int(cooldown_seconds or 1))
        super().__init__(
            "image host blocked: host=%s status=%s cooldown=%ss"
            % (host, self.status_code, self.cooldown_seconds)
        )


class HostCoolingDownError(RuntimeError):
    """该域名仍在冷却期：本次没有发出任何请求（连一次必然失败的往返都省了）。

    属性：
        host               域名
        remaining_seconds  还需等待的秒数（worker 据此设置任务的 next_retry_time）
    """

    def __init__(self, host: str, remaining_seconds: float) -> None:
        self.host = host
        self.remaining_seconds = max(1.0, float(remaining_seconds or 1.0))
        super().__init__(
            "image host cooling down: host=%s remaining=%ds"
            % (host, int(self.remaining_seconds))
        )


class HostCircuitBreaker:
    """按域名的封禁熔断器（进程内状态，不落库、不跨节点共享）。

    为什么不落库：冷却状态只影响"本进程要不要发起这个请求"，是纯性能/礼貌性优化；
    落库会引入额外写放大与多节点一致性问题，收益不抵成本。多节点各自熔断是安全的
    —— 最坏情况是 N 个节点各撞一次，而不是每轮都撞。

    参数：
        cooldown_seconds      首次封禁的冷却秒数（默认 300）
        cooldown_max_seconds  冷却上限秒数（默认 1800），连续封禁按 2 倍递增到这个上限
        clock                 单调时钟函数（注入以便单测），默认 time.monotonic
    """

    def __init__(
        self,
        cooldown_seconds: int = DEFAULT_COOLDOWN_SECONDS,
        cooldown_max_seconds: int = DEFAULT_COOLDOWN_MAX_SECONDS,
        clock=time.monotonic,
    ) -> None:
        # 下界/上界保护：冷却至少 1 秒、上限不小于初始值，避免配置写反导致
        # "永不冷却"或"冷却 0 秒"这类静默失效
        self._cooldown_seconds = max(1, int(cooldown_seconds or DEFAULT_COOLDOWN_SECONDS))
        self._cooldown_max_seconds = max(
            self._cooldown_seconds, int(cooldown_max_seconds or DEFAULT_COOLDOWN_MAX_SECONDS)
        )
        self._clock = clock
        self._lock = threading.Lock()
        self._blocked_until: Dict[str, float] = {}
        self._consecutive: Dict[str, int] = {}
        #: 累计被判定为封禁的次数（仅用于日志/排障，不参与判定）
        self._blocked_total = 0

    # ------------------------------------------------------------------ 查询
    def is_cooling_down(self, host: str) -> Tuple[bool, float]:
        """该域名是否仍在冷却期。

        输入：host（host_of 的返回值；空串表示未知域名，直接放行）。
        输出：(是否冷却中, 剩余秒数)。未冷却时剩余秒数为 0。
        """
        if not host:
            return False, 0.0
        now = self._clock()
        with self._lock:
            until = self._blocked_until.get(host)
            if until is None:
                return False, 0.0
            if until <= now:
                # 冷却自然到期：顺手清理，避免字典随访问过的域名无限增长
                self._blocked_until.pop(host, None)
                return False, 0.0
            return True, float(until - now)

    # ------------------------------------------------------------------ 记录
    def record_blocked(self, host: str, status_code: int) -> int:
        """记录一次"被源站封禁"，并返回本次的冷却秒数。

        输入：host、源站状态码（仅用于日志，判定已在调用方完成）。
        输出：本次冷却秒数（调用方写进 HostBlockedError / 任务的 next_retry_time）。

        退避曲线：第 1 次 300s，第 2 次 600s，第 3 次 1200s，第 4 次起封顶 1800s。
        为什么指数退避：连续被封说明对端风控在持续观察我们的出口 IP，固定间隔重试等于
        "按时提醒对方我们还在"，只会延长封禁。
        """
        if not host:
            return self._cooldown_seconds
        now = self._clock()
        with self._lock:
            attempts = int(self._consecutive.get(host, 0)) + 1
            self._consecutive[host] = attempts
            self._blocked_total += 1
            # 2 的幂增长；attempts 做大时截断指数，避免移位溢出
            exponent = min(attempts - 1, 8)
            cooldown = min(
                self._cooldown_max_seconds, self._cooldown_seconds * (2 ** exponent)
            )
            until = now + cooldown
            # 只延长不缩短：并发线程可能同时记录，保留更晚的解封时刻
            current = self._blocked_until.get(host)
            if current is None or until > current:
                self._blocked_until[host] = until
            return int(cooldown)

    def record_success(self, host: str) -> None:
        """记录一次成功取图：清空该域名的连败计数与冷却。

        为什么成功就清零：封禁往往只是短时频控，站点恢复后不应继续被我们自己的退避表
        压着；清零后再被封会重新从 300s 起算。
        """
        if not host:
            return
        with self._lock:
            self._consecutive.pop(host, None)
            self._blocked_until.pop(host, None)

    # ------------------------------------------------------------------ 观测
    def snapshot(self) -> dict:
        """返回当前熔断状态快照（供健康检查/排障日志使用）。

        输出：{"blocked_total": int, "cooling_down": {host: 剩余秒}, "consecutive_blocks": {...}}
        """
        now = self._clock()
        with self._lock:
            cooling = {
                host: round(max(0.0, until - now), 1)
                for host, until in self._blocked_until.items()
                if until > now
            }
            return {
                "blocked_total": self._blocked_total,
                "cooling_down": cooling,
                "consecutive_blocks": dict(self._consecutive),
            }
