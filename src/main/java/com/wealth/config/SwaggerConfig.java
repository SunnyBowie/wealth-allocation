package com.wealth.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI 配置
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI wealthOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("智能个人资产配置与基金定投推荐系统 API")
                        .description("基于马科维茨均值-方差模型的个人财富管理平台，提供风险测评、多账户资产管理、资产配置建议与智能定投模拟。")
                        .version("1.0.0")
                        .contact(new Contact().name("Wealth Team")));
    }
}
