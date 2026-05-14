package com.movie.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration // 告诉 Spring Boot 这是一个配置类
public class MilvusConfig {

    // 读取 application.yml 里的配置，如果没写则默认填 localhost
    @Value("${vector.milvus.host:localhost}")
    private String host;

    @Value("${vector.milvus.port:19530}")
    private int port;

    @Bean // 核心！告诉 Spring Boot 用这个方法来生成工具人 (Bean)
    public MilvusServiceClient milvusClient() {
        ConnectParam connectParam = ConnectParam.newBuilder()
                .withHost(host)
                .withPort(port)
                .build();
        return new MilvusServiceClient(connectParam);
    }
}
