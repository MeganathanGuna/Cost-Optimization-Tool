package com.example.newcost.service;

import com.example.newcost.awscontext.AwsRequestContext;
import com.example.newcost.awscontext.StsCredentialProvider;
import com.example.newcost.model.RdsRecommendationDTO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.*;
import software.amazon.awssdk.services.pricing.PricingClient;
import software.amazon.awssdk.services.pricing.model.*;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.rds.model.DBInstance;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesResponse;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class RdsService {

    private final ObjectFactory<AwsRequestContext> awsContextFactory;
    private final StsCredentialProvider stsCredentialProvider;

    public RdsService(ObjectFactory<AwsRequestContext> awsContextFactory,
                      StsCredentialProvider stsCredentialProvider) {
        this.awsContextFactory = awsContextFactory;
        this.stsCredentialProvider = stsCredentialProvider;
    }

    public List<RdsRecommendationDTO> getRdsRecommendations(String region) {
        AwsRequestContext context = awsContextFactory.getObject();
        Region awsregion = Region.of(context.getRegion());
        AwsCredentialsProvider creds = stsCredentialProvider.getSdkV2CredentialsProvider();

        RdsClient rdsClient = RdsClient.builder()
                .region(awsregion)
                .credentialsProvider(creds)
                .build();

        DescribeDbInstancesResponse response = rdsClient.describeDBInstances();
        List<RdsRecommendationDTO> list = new ArrayList<>();

        for (DBInstance db : response.dbInstances()) {
            RdsRecommendationDTO dto = new RdsRecommendationDTO();
            dto.setDbInstanceIdentifier(db.dbInstanceIdentifier());
            dto.setDbClusterIdentifier(db.dbClusterIdentifier());
            dto.setEngine(db.engine());
            dto.setCurrentInstanceTypes(List.of(db.dbInstanceClass()));
            dto.setCurrentStorageType(db.storageType());

            try {
                dto.setUtilization(getCpuUtilization(db.dbInstanceIdentifier(), awsregion, creds));
            } catch (Exception e) {
                dto.setUtilization("Unavailable");
            }

            String ondemandPrice = getRdsOnDemandPrice(db.dbInstanceClass(), region, db.engine(), creds);
            dto.setCurrentOndemandPrice(ondemandPrice);
            dto.setRecommendedOndemandPrice("N/A"); // Placeholder
            dto.setRecommendedInstanceTypes(List.of("N/A")); // Placeholder

            list.add(dto);
        }

        return list;
    }

    private String getCpuUtilization(String dbInstanceId, Region region, AwsCredentialsProvider creds) {
        CloudWatchClient cw = CloudWatchClient.builder()
                .region(region)
                .credentialsProvider(creds)
                .build();

        Instant endTime = Instant.now();
        Instant startTime = endTime.minusSeconds(7 * 24 * 3600);

        GetMetricStatisticsResponse response = cw.getMetricStatistics(GetMetricStatisticsRequest.builder()
                .namespace("AWS/RDS")
                .metricName("CPUUtilization")
                .dimensions(Dimension.builder().name("DBInstanceIdentifier").value(dbInstanceId).build())
                .startTime(startTime)
                .endTime(endTime)
                .period(86400)
                .statistics(Statistic.AVERAGE)
                .build());

        return response.datapoints().stream()
                .max(Comparator.comparing(Datapoint::timestamp))
                .map(dp -> String.format("%.2f%%", dp.average()))
                .orElse("N/A");
    }

    private String getRdsOnDemandPrice(String instanceType, String regionCode, String engine, AwsCredentialsProvider creds) {
        try {
            PricingClient pricingClient = PricingClient.builder()
                    .region(Region.US_EAST_1) // Pricing API is only in us-east-1
                    .credentialsProvider(creds)
                    .build();

            String regionName = mapRegionCodeToName(regionCode);

            GetProductsRequest request = GetProductsRequest.builder()
                    .serviceCode("AmazonRDS")
                    .filters(
                            Filter.builder().field("instanceType").value(instanceType).type(FilterType.TERM_MATCH).build(),
                            Filter.builder().field("location").value(regionName).type(FilterType.TERM_MATCH).build(),
                            Filter.builder().field("databaseEngine").value(engine.toLowerCase()).type(FilterType.TERM_MATCH).build()
                    )
                    .build();

            GetProductsResponse response = pricingClient.getProducts(request);
            if (!response.priceList().isEmpty()) {
                String price = response.priceList().get(0).toString();
                return extractOndemandPrice(price);
            }
        } catch (Exception e) {
            return "Unavailable";
        }
        return "N/A";
    }

    private String extractOndemandPrice(String json) {
        try {
            int index = json.indexOf("USD");
            if (index != -1) {
                String sub = json.substring(index + 5, index + 15).replaceAll("\"|}", "").trim();
                return "$" + sub;
            }
        } catch (Exception e) {
            return "N/A";
        }
        return "N/A";
    }

    private String mapRegionCodeToName(String regionCode) {
        Map<String, String> map = Map.of(
                "ap-south-1", "Asia Pacific (Mumbai)",
                "us-east-1", "US East (N. Virginia)",
                "us-west-2", "US West (Oregon)"
        );
        return map.getOrDefault(regionCode, regionCode);
    }
}
