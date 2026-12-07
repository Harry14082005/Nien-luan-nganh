package com.nhom8.nien_luan_nganh.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Configuration
@ConfigurationProperties(prefix = "ai.groq")
@Getter
@Setter
public class AiPricingProperties {

    private Map<String, ModelPrice> pricing = new HashMap<>();

    private BigDecimal defaultInputPerMillion = new BigDecimal("0.15");
    private BigDecimal defaultOutputPerMillion = new BigDecimal("0.60");

    @Getter
    @Setter
    public static class ModelPrice {
        private BigDecimal inputPerMillion = new BigDecimal("0.15");
        private BigDecimal outputPerMillion = new BigDecimal("0.60");
    }

    public BigDecimal calculateCostUsd(String model, int promptTokens, int completionTokens) {
        ModelPrice price = resolvePrice(model);
        BigDecimal million = new BigDecimal("1000000");

        BigDecimal inputCost = price.getInputPerMillion()
                .multiply(BigDecimal.valueOf(Math.max(0, promptTokens)))
                .divide(million, 6, RoundingMode.HALF_UP);

        BigDecimal outputCost = price.getOutputPerMillion()
                .multiply(BigDecimal.valueOf(Math.max(0, completionTokens)))
                .divide(million, 6, RoundingMode.HALF_UP);

        return inputCost.add(outputCost);
    }

    private ModelPrice resolvePrice(String model) {
        if (model != null && !model.isBlank()) {
            ModelPrice direct = pricing.get(model);
            if (direct != null) {
                return direct;
            }
            for (Map.Entry<String, ModelPrice> entry : pricing.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(model.trim())) {
                    return entry.getValue();
                }
            }
        }
        ModelPrice fallback = new ModelPrice();
        fallback.setInputPerMillion(defaultInputPerMillion);
        fallback.setOutputPerMillion(defaultOutputPerMillion);
        return fallback;
    }
}

