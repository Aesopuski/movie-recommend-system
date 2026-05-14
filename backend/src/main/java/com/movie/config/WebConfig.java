package com.movie.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 意思是：当遇到 /posters/ 开头的请求时，去电脑本地的 E:/毕设/images/ 目录下找图片
        registry.addResourceHandler("/posters/**")
                .addResourceLocations("file:E:/毕设/images/"); // 请改成你存放图片的真实路径
    }
}