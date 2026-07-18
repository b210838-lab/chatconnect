package com.suprith.chatconnect.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {

        // Serves files saved to the "uploads" folder next to the running app
        // (kept outside the jar so files persist across restarts and rebuilds)
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/");

    }

}
