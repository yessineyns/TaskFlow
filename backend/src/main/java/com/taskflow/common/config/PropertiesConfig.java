package com.taskflow.common.config;

import com.taskflow.common.security.JwtProperties;
import com.taskflow.user.AdminProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, AdminProperties.class})
public class PropertiesConfig {
}
