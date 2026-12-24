package com.example.ht;

import com.example.ht.common.Result;
import com.example.ht.onboard.service.MerchantOnboardService;
import com.example.ht.util.MerUtil;
import com.example.ht.websocket.WebSocketEventListener;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigureOrder;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * HT后端项目主启动类
 *
 * @author ht
 * @since 2024-01-01
 *
 * 注意：@EnableScheduling 已收敛到 {@link com.example.ht.config.SchedulingConfig}，
 * 通过 application.yml 的 app.scheduling.enabled 开关控制（默认开启）。
 * 本地连远程 DB 调试 H5 时可关闭，避免定时任务占满 HikariCP 连接池。
 */
@SpringBootApplication
@MapperScan("com.example.ht.*.mapper,com.example.ht.mapper")
@EnableTransactionManagement
@EnableAsync
public class    HtBackendApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(HtBackendApplication.class);
        app.addListeners(new ApplicationListener<ApplicationReadyEvent>() {
            @Override
            public void onApplicationEvent(ApplicationReadyEvent event) {
                ApplicationContext context = event.getApplicationContext();
                String[] listeners = context.getBeanNamesForType(WebSocketEventListener.class);
                System.out.println("WebSocketEventListener 注册状态: " + (listeners.length > 0 ? "已注册" : "未注册"));

                // 检查所有ApplicationListener
                String[] allListeners = context.getBeanNamesForType(ApplicationListener.class);
                System.out.println("注册的ApplicationListener数量: " + allListeners.length);
                for (String listener : allListeners) {
                    System.out.println("监听器: " + listener);
                }
            }
        });
        app.run(args);
    }


    @Autowired
    private MerchantOnboardService onboardService;

    @Override
    public void run(String... args) throws Exception {
//        onboardService.openMerchantBusi("ONB2013222216793075712", null);

//        Result<String> stringResult = MerUtil.applyQuery();
//        System.out.println();
//        onboardService.openMerchantBusi("ONB2013222216793075712", null);

    }
}
