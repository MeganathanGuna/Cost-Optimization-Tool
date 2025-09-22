package com.example.newcost.service;

import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicSessionCredentials;
import com.amazonaws.services.costexplorer.AWSCostExplorer;
import com.amazonaws.services.costexplorer.AWSCostExplorerClientBuilder;
import com.amazonaws.services.costexplorer.model.*;
import com.example.newcost.awscontext.StsCredentialProvider;
import com.example.newcost.model.CostDataDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
public class AwsCostService {

    private static final Logger logger = LoggerFactory.getLogger(AwsCostService.class);
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final StsCredentialProvider stsCredentialProvider;

    @Autowired
    public AwsCostService(StsCredentialProvider stsCredentialProvider) {
        this.stsCredentialProvider = stsCredentialProvider;
    }

    public CostDataDTO getCostData(int month, int year, String region) {
        CostDataDTO costData = new CostDataDTO();

        try {
            // Use temporary credentials via STS AssumeRole for target account
            BasicSessionCredentials sessionCredentials = stsCredentialProvider.getSdkV1Credentials();

            AWSCostExplorer costExplorer = AWSCostExplorerClientBuilder.standard()
                    .withRegion("us-east-1") // Cost Explorer supported region
                    .withCredentials(new AWSStaticCredentialsProvider(sessionCredentials))
                    .build();

            YearMonth yearMonth = YearMonth.of(year, month);
            LocalDate startDate = yearMonth.atDay(1);
            LocalDate endDate = yearMonth.atEndOfMonth().plusDays(1);

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            String start = startDate.format(formatter);
            String end = endDate.format(formatter);
            DateInterval interval = new DateInterval().withStart(start).withEnd(end);

            // Parallel tasks
            CompletableFuture<Void> totalFuture = CompletableFuture.runAsync(() -> {
                try {
                    GetCostAndUsageRequest totalRequest = new GetCostAndUsageRequest()
                            .withTimePeriod(interval)
                            .withGranularity("MONTHLY")
                            .withMetrics("UnblendedCost");

                    GetCostAndUsageResult totalResult = costExplorer.getCostAndUsage(totalRequest);
                    if (!totalResult.getResultsByTime().isEmpty()) {
                        String total = totalResult.getResultsByTime().get(0)
                                .getTotal().get("UnblendedCost").getAmount();
                        costData.setEstimatedGrandTotal(formatAmount(total));
                    }
                } catch (Exception e) {
                    logger.error("Error fetching total cost: {}", e.getMessage(), e);
                }
            }, executor);

            CompletableFuture<Void> serviceFuture = CompletableFuture.runAsync(() -> {
                try {
                    GetCostAndUsageRequest serviceRequest = new GetCostAndUsageRequest()
                            .withTimePeriod(interval)
                            .withGranularity("MONTHLY")
                            .withMetrics("UnblendedCost")
                            .withGroupBy(new GroupDefinition().withType("DIMENSION").withKey("SERVICE"));

                    GetCostAndUsageResult serviceResult = costExplorer.getCostAndUsage(serviceRequest);
                    if (!serviceResult.getResultsByTime().isEmpty()) {
                        ResultByTime result = serviceResult.getResultsByTime().get(0);
                        Map<String, Double> serviceCosts = result.getGroups().stream()
                                .collect(Collectors.toMap(
                                        g -> normalizeServiceName(g.getKeys().get(0)),
                                        g -> Double.parseDouble(g.getMetrics().get("UnblendedCost").getAmount()),
                                        Double::sum));

                        serviceCosts.entrySet().stream()
                                .max(Map.Entry.comparingByValue())
                                .ifPresent(entry -> {
                                    costData.setHighestServiceName(entry.getKey());
                                    costData.setHighestServiceSpend(formatAmount(String.valueOf(entry.getValue())));
                                });
                    }
                } catch (Exception e) {
                    logger.error("Error fetching service costs: {}", e.getMessage(), e);
                }
            }, executor);

            CompletableFuture<Void> regionFuture = CompletableFuture.runAsync(() -> {
                try {
                    GetCostAndUsageRequest regionRequest = new GetCostAndUsageRequest()
                            .withTimePeriod(interval)
                            .withGranularity("MONTHLY")
                            .withMetrics("UnblendedCost")
                            .withGroupBy(new GroupDefinition().withType("DIMENSION").withKey("REGION"));

                    GetCostAndUsageResult regionResult = costExplorer.getCostAndUsage(regionRequest);
                    if (!regionResult.getResultsByTime().isEmpty()) {
                        ResultByTime result = regionResult.getResultsByTime().get(0);
                        result.getGroups().stream()
                                .max(Comparator.comparingDouble(
                                        g -> Double.parseDouble(g.getMetrics().get("UnblendedCost").getAmount())))
                                .ifPresent(g -> {
                                    costData.setHighestRegionName(normalizeRegionName(g.getKeys().get(0)));
                                    costData.setHighestRegionSpend(formatAmount(g.getMetrics().get("UnblendedCost").getAmount()));
                                });
                    }
                } catch (Exception e) {
                    logger.error("Error fetching region costs: {}", e.getMessage(), e);
                }
            }, executor);

            CompletableFuture.allOf(totalFuture, serviceFuture, regionFuture).join();

        } catch (Exception e) {
            logger.error("Failed to fetch cost data for {}/{}: {}", month, year, e.getMessage(), e);
        }

        return costData;
    }

    private String normalizeServiceName(String serviceName) {
        return serviceName.replace("Amazon ", "").replace("AWS ", "");
    }

    private String normalizeRegionName(String code) {
        return switch (code) {
            case "ap-south-1" -> "AP South (Mumbai)";
            case "us-east-1" -> "US East (N. Virginia)";
            case "us-west-2" -> "US West (Oregon)";
            case "eu-west-1" -> "EU (Ireland)";
            default -> code;
        };
    }

    private String formatAmount(String amount) {
        try {
            double val = Double.parseDouble(amount);
            return String.format("%.2f", val);
        } catch (NumberFormatException e) {
            return amount;
        }
    }
}
