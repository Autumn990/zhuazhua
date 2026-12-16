package com.zhuazhua;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.zhuazhua.module.*.mapper")
@SpringBootApplication
public class ZhuazhuaApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZhuazhuaApplication.class, args);
    }
}
