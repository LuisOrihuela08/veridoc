package com.veridoc.backend.config;

import com.veridoc.backend.domain.DocumentRecord;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.textract.TextractClient;

@Configuration
public class AwsConfig {

    @Bean
    public DynamoDbTable<DocumentRecord> documentTable(
            DynamoDbEnhancedClient enhancedClient,
            @Value("${veridoc.dynamodb.table-name:VeriDocDocuments}") String tableName
    ) {
        return enhancedClient.table(tableName, TableSchema.fromBean(DocumentRecord.class));
    }

    @Bean
    @ConditionalOnProperty(name = "veridoc.aws.mock-textract", havingValue = "false")
    public TextractClient textractClient(
            @Value("${spring.cloud.aws.region.static:us-east-1}") String awsRegion
    ) {
        return TextractClient.builder()
                .region(Region.of(awsRegion))
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "veridoc.aws.mock-step-functions", havingValue = "false")
    public SfnClient sfnClient(
            @Value("${spring.cloud.aws.region.static:us-east-1}") String awsRegion
    ) {
        return SfnClient.builder()
                .region(Region.of(awsRegion))
                .build();
    }

    @Bean
    public OpenAPI veridocOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("VeriDoc - Intelligent Document Processing API")
                        .version("1.0.0")
                        .description("API REST para carga, consulta, validación financiera y aprobación manual de facturas y comprobantes."));
    }

    @Bean
    public WebMvcConfigurer corsConfigurer(
            @Value("${veridoc.cors.allowed-origins:http://localhost:5173,http://localhost:3000,https://*.amplifyapp.com}") String[] allowedOrigins
    ) {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                        .allowedOriginPatterns(allowedOrigins)
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        .allowedHeaders("*");
            }
        };
    }
}
