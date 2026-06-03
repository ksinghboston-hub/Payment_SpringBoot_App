package com.wex.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class TreasuryApiClient {

    private static final Logger log = LoggerFactory.getLogger(TreasuryApiClient.class);

    // Approximate rates used only when treasury.api.fallback-enabled=true
    private static final Map<String, BigDecimal> FALLBACK_RATES = new HashMap<>();
    static {
        FALLBACK_RATES.put("Euro", new BigDecimal("0.915"));
        FALLBACK_RATES.put("Canadian Dollar", new BigDecimal("1.364"));
        FALLBACK_RATES.put("Japanese Yen", new BigDecimal("149.50"));
        FALLBACK_RATES.put("British Pound", new BigDecimal("0.787"));
        FALLBACK_RATES.put("Australian Dollar", new BigDecimal("1.532"));
        FALLBACK_RATES.put("Mexican Peso", new BigDecimal("17.15"));
        FALLBACK_RATES.put("Swedish Krona", new BigDecimal("10.42"));
    }

    @Value("${treasury.api.base-url}")
    private String baseUrl;

    @Value("${treasury.api.fallback-enabled:false}")
    private boolean fallbackEnabled;

    private final RestTemplate restTemplate;

    public TreasuryApiClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public BigDecimal getExchangeRate(String currency, LocalDate purchaseDate) {
        if (fallbackEnabled) {
            log.warn("Fallback mode is ON — using hardcoded exchange rate for '{}' (not from Treasury API)", currency);
            return FALLBACK_RATES.get(currency);
        }

        LocalDate sixMonthsAgo = purchaseDate.minusMonths(6);
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE;

        String url = UriComponentsBuilder.fromHttpUrl(baseUrl)
                .queryParam("fields", "currency,exchange_rate,record_date")
                .queryParam("filter",
                        "currency:eq:" + currency
                        + ",record_date:lte:" + purchaseDate.format(formatter)
                        + ",record_date:gte:" + sixMonthsAgo.format(formatter))
                .queryParam("sort", "-record_date")
                .queryParam("page[size]", "1")
                .toUriString();

        TreasuryResponse response;
        try {
            log.info("Calling Treasury API: {}", url);
            response = restTemplate.getForObject(url, TreasuryResponse.class);
        } catch (ResourceAccessException e) {
            log.error("Network error reaching Treasury API: {}", e.getMessage());
            throw new IllegalArgumentException(
                "Unable to retrieve exchange rate: the Treasury API could not be reached (network error). " +
                "Please try again later.");
        } catch (HttpClientErrorException e) {
            log.error("Treasury API returned client error {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalArgumentException(
                "Unable to retrieve exchange rate: the Treasury API rejected the request (" +
                e.getStatusCode() + "). Please check the currency name and try again.");
        } catch (HttpServerErrorException e) {
            log.error("Treasury API returned server error {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalArgumentException(
                "Unable to retrieve exchange rate: the Treasury API is temporarily unavailable. " +
                "Please try again later.");
        } catch (RestClientException e) {
            log.error("Unexpected error calling Treasury API: {}", e.getMessage());
            throw new IllegalArgumentException(
                "Unable to retrieve exchange rate: an unexpected error occurred. Please try again later.");
        }

        if (response != null && response.getData() != null && !response.getData().isEmpty()) {
            return response.getData().get(0).getExchangeRate();
        }

        return null;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TreasuryResponse {

        @JsonProperty("data")
        private List<ExchangeRateEntry> data;

        public List<ExchangeRateEntry> getData() { return data; }
        public void setData(List<ExchangeRateEntry> data) { this.data = data; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ExchangeRateEntry {

        @JsonProperty("currency")
        private String currency;

        @JsonProperty("exchange_rate")
        private BigDecimal exchangeRate;

        @JsonProperty("record_date")
        private String recordDate;

        public String getCurrency() { return currency; }
        public void setCurrency(String currency) { this.currency = currency; }

        public BigDecimal getExchangeRate() { return exchangeRate; }
        public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }

        public String getRecordDate() { return recordDate; }
        public void setRecordDate(String recordDate) { this.recordDate = recordDate; }
    }
}
