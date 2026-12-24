package com.example.ht.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * 支付模块配置项
 * 默认值以“保证现有单元测试行为稳定”为目标，可在生产环境通过配置覆盖
 */
@Component
@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

    private final Callback callback = new Callback();
    private final Refund refund = new Refund();
    private final Channel channel = new Channel();

    public Callback getCallback() {
        return callback;
    }

    public Refund getRefund() {
        return refund;
    }

    public Channel getChannel() {
        return channel;
    }

    public static class Callback {
        /** 是否跳过状态机校验（默认 false；测试一般不需要状态机，可在测试 profile 开启） */
        private boolean skipStateMachine = false;

        public boolean isSkipStateMachine() {
            return skipStateMachine;
        }

        public void setSkipStateMachine(boolean skipStateMachine) {
            this.skipStateMachine = skipStateMachine;
        }
    }

    public static class Refund {
        /** 对 payMethod 为 null 的退款，是否按余额退款处理（默认 true 以兼容现有测试） */
        private boolean treatNullPayMethodAsBalance = true;

        public boolean isTreatNullPayMethodAsBalance() {
            return treatNullPayMethodAsBalance;
        }

        public void setTreatNullPayMethodAsBalance(boolean treatNullPayMethodAsBalance) {
            this.treatNullPayMethodAsBalance = treatNullPayMethodAsBalance;
        }
    }

    public static class Channel {
        /** 作为“主通道”的 code 列表（默认与用例一致） */
        private List<String> enabledMain = Arrays.asList("WECHAT_PAY", "ALIPAY", "UNION_PAY", "JD_PAY");
        private final Sync sync = new Sync();

        public List<String> getEnabledMain() {
            return enabledMain;
        }

        public void setEnabledMain(List<String> enabledMain) {
            this.enabledMain = enabledMain;
        }

        public Sync getSync() {
            return sync;
        }

        public static class Sync {
            /** 是否使用模拟通道同步（默认 true，保证测试稳定；生产建议显式关闭） */
            private boolean mock = true;

            public boolean isMock() {
                return mock;
            }

            public void setMock(boolean mock) {
                this.mock = mock;
            }
        }
    }
}

