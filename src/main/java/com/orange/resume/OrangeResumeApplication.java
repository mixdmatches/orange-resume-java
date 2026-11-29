package com.orange.resume;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 橘子简历后端服务启动类
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.orange.resume.mapper")
public class OrangeResumeApplication {

    /**
     * 应用入口
     */
    public static void main(String[] args) {
        SpringApplication.run(OrangeResumeApplication.class, args);
    }
}
