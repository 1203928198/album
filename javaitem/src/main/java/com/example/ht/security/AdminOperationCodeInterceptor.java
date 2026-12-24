package com.example.ht.security;

import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdministratorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 管理员写操作统一操作码门禁。
 *
 * <p>只要当前登录身份是后台管理员，所有 POST/PUT/PATCH/DELETE 请求都必须携带
 * {@code X-Admin-Operation-Code}。因此即使绕过管理端页面直接调用接口，后端仍会拒绝。</p>
 */
@Component
@RequiredArgsConstructor
public class AdminOperationCodeInterceptor implements HandlerInterceptor {

    public static final String HEADER_NAME = "X-Admin-Operation-Code";

    private final AdministratorMapper administratorMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 登录用于取得新身份；即使请求带有浏览器残留的旧管理员 token，也不得要求操作码。
        if (isExemptFromOperationCode(request) || !isWriteMethod(request.getMethod())
                || !SecurityUserUtil.isBackofficeAdministrator()) {
            return true;
        }

        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            throw new BusinessException(401, "管理员登录状态已失效，请重新登录");
        }

        String operationCode = request.getHeader(HEADER_NAME);
        if (operationCode == null || operationCode.trim().isEmpty()) {
            throw new BusinessException(400, "请输入操作码");
        }

        Administrator administrator = administratorMapper.selectById(adminId);
        if (administrator == null || administrator.getStatus() == null || administrator.getStatus() != 0) {
            throw new BusinessException(403, "管理员账号不存在或已被禁用");
        }
        String encoded = administrator.getOperationCode();
        if (encoded == null || encoded.trim().isEmpty()) {
            throw new BusinessException(403, "当前管理员尚未设置操作码，请联系系统管理员");
        }
        if (!passwordEncoder.matches(operationCode, encoded)) {
            throw new BusinessException(400, "操作码错误");
        }
        return true;
    }

    private static boolean isWriteMethod(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }

    /**
     * 不需要操作码的写接口。
     *
     * <p>除了登录，还包括"短信重置密码"两个接口：操作密码忘记时，重置操作本身若还要求操作码，
     * 就形成"忘操作码 → 改不了 → 永远改不了"的死锁。这类接口的身份凭证是
     * "登录态 + 发送到绑定手机号的短信验证码"，比操作码更强，因此放行。</p>
     *
     * <p>【2026-10-30 新增】文件上传类接口（{@code /local-file/upload}、{@code /upload/dto}、
     * {@code /upload/dtot}、{@code /upload/batch}、{@code /upload/from-url}、{@code /upload-text}）一并放行：
     * 这些接口只把文件写进存储，不修改任何业务配置/数据；而管理端有 9+ 个页面要上传图片
     * （商品图、店铺图、官网 LOGO / Favicon、支付图标、会员卡背景等），每传一次都要求输入操作码
     * 在实际使用中不可接受（甲方反馈：上传网站 LOGO / 浏览器小图标时被要求输操作密码）。
     * 真正"保存/修改数据"的动作（如 {@code /admin/system-config/batch-update}、"官网设置"的保存按钮）
     * 仍然强制校验操作码，安全边界不变。前端白名单见 admin-panel utils/request.js，
     * 两处必须保持一致，否则会出现"弹了弹窗但后端不校验"或"没弹窗却被后端拒绝"。</p>
     *
     * <p>【2026-11-02 新增】搜图服务页的「重新读取统计」一并放行：
     * {@code POST /admin/image-search-services/sync/refresh} 只是让后端按当前时间窗口重读/重算
     * 一份统计快照（读 ES / Qdrant / MySQL 后写回统计缓存），不新增、不修改、不删除任何业务数据；
     * 而它是排查同步问题的高频动作，甲方反馈每点一次都要输操作码（需求：删除重新读取统计的操作码校验）。
     * 放行范围严格限定为"POST + 该精确路径"，不放开 {@code /admin/image-search-services/**} 整段：
     * 该控制器下还有新增/修改/删除服务配置等真正的写接口，它们必须继续校验操作码。
     * 管理员身份、接口权限（{@code @RequireAdminPermission} 等）校验不受影响。
     * 前端白名单见 admin-panel {@code utils/request.js#requiresOperationCode}，两处必须同步修改。</p>
     */
    private static boolean isExemptFromOperationCode(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        if ("/auth/login".equals(path) || "/auth/devAdminLogin".equals(path)) {
            return true;
        }
        // 仅豁免明确的上传动作；管理员身份、上传权限和文件校验仍由原链路负责。
        // 保存业务配置、删除/移动文件等动作继续要求操作码。与管理端请求策略保持一致。
        if ("POST".equalsIgnoreCase(request.getMethod()) && java.util.Arrays.asList(
                "/local-file/upload", "/local-file/upload/dto", "/local-file/upload/dtot",
                "/local-file/upload/batch", "/local-file/upload/from-url", "/local-file/upload-text").contains(path)) {
            return true;
        }
        // 「重新读取统计」：只重算统计快照，不改业务数据；限定 POST + 精确路径，见方法注释。
        if ("POST".equalsIgnoreCase(request.getMethod())
                && "/admin/image-search-services/sync/refresh".equals(path)) {
            return true;
        }
        return "/administrator/password/reset-code".equals(path)
                || "/administrator/password/reset".equals(path);
    }
}
