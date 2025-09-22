package com.example.newcost.service;

import com.example.newcost.awscontext.AwsRequestContext;
import com.example.newcost.awscontext.StsCredentialProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.services.computeoptimizer.ComputeOptimizerClient;
import software.amazon.awssdk.services.computeoptimizer.model.*;
import software.amazon.awssdk.services.pricing.PricingClient;
import software.amazon.awssdk.services.pricing.model.*;
import software.amazon.awssdk.services.pricing.model.FilterType;
import software.amazon.awssdk.services.pricing.model.Filter;

import java.util.*;

@Service
public class ComputeOptimizerService {

    private final StsCredentialProvider stsCredentialProvider;
    private final AwsRequestContext requestContext;

    @Autowired
    public ComputeOptimizerService(StsCredentialProvider stsCredentialProvider,
                                   AwsRequestContext requestContext) {
        this.stsCredentialProvider = stsCredentialProvider;
        this.requestContext = requestContext;
    }

    public List<InstanceRecommendation> getEc2InstanceRecommendations(String region) {
        List<InstanceRecommendation> allRecommendations = new ArrayList<>();

        AwsCredentialsProvider creds = stsCredentialProvider.getSdkV2CredentialsProvider();

        ComputeOptimizerClient client = ComputeOptimizerClient.builder()
                .region(software.amazon.awssdk.regions.Region.of(region))
                .credentialsProvider(creds)
                .build();

        GetEc2InstanceRecommendationsRequest request = GetEc2InstanceRecommendationsRequest.builder()
                .recommendationPreferences(RecommendationPreferences.builder()
                        .cpuVendorArchitectures(CpuVendorArchitecture.AWS_ARM64, CpuVendorArchitecture.CURRENT)
                        .build())
                .build();

        try {
            GetEc2InstanceRecommendationsResponse response = client.getEC2InstanceRecommendations(request);
            allRecommendations.addAll(response.instanceRecommendations());
        } catch (ComputeOptimizerException e) {
            System.err.println("Error fetching recommendations: " + e.awsErrorDetails().errorMessage());
        } finally {
            client.close();
        }

        return allRecommendations;
    }

    public double getOnDemandPrice(String instanceType, String region) {
        if (instanceType == null || instanceType.isBlank()) return 0.0;

        try {
            String pricingRegion = getPricingRegion(region);
            AwsCredentialsProvider creds = stsCredentialProvider.getSdkV2CredentialsProvider();

            PricingClient pricingClient = PricingClient.builder()
                    .region(software.amazon.awssdk.regions.Region.of("us-east-1")) // fixed region for pricing
                    .credentialsProvider(creds)
                    .build();

            GetProductsRequest request = GetProductsRequest.builder()
                    .serviceCode("AmazonEC2")
                    .filters(
                            Filter.builder().type(FilterType.TERM_MATCH).field("instanceType").value(instanceType).build(),
                            Filter.builder().type(FilterType.TERM_MATCH).field("location").value(pricingRegion).build(),
                            Filter.builder().type(FilterType.TERM_MATCH).field("operatingSystem").value("Linux").build(),
                            Filter.builder().type(FilterType.TERM_MATCH).field("tenancy").value("Shared").build(),
                            Filter.builder().type(FilterType.TERM_MATCH).field("preInstalledSw").value("NA").build(),
                            Filter.builder().type(FilterType.TERM_MATCH).field("capacitystatus").value("Used").build()
                    )
                    .formatVersion("aws_v1")
                    .maxResults(1)
                    .build();

            GetProductsResponse response = pricingClient.getProducts(request);

            if (!response.priceList().isEmpty()) {
                String priceJson = response.priceList().get(0).toString();
                return parsePriceFromJson(priceJson);
            }

        } catch (Exception e) {
            System.err.println("Error fetching price for " + instanceType + ": " + e.getMessage());
        }

        return 0.0;
    }

    private double parsePriceFromJson(String priceJson) {
        try {
            JsonNode rootNode = new ObjectMapper().readTree(priceJson);
            JsonNode terms = rootNode.path("terms").path("OnDemand");

            for (Iterator<Map.Entry<String, JsonNode>> termIter = terms.fields(); termIter.hasNext(); ) {
                JsonNode priceDimensions = termIter.next().getValue().path("priceDimensions");
                for (Iterator<Map.Entry<String, JsonNode>> dimIter = priceDimensions.fields(); dimIter.hasNext(); ) {
                    JsonNode dim = dimIter.next().getValue();
                    String price = dim.path("pricePerUnit").path("USD").asText();
                    if (!price.isEmpty()) return Double.parseDouble(price);
                }
            }
        } catch (Exception e) {
            System.err.println("Price parsing error: " + e.getMessage());
        }

        return 0.0;
    }

    private String getPricingRegion(String region) {
        return switch (region) {
            case "us-east-1" -> "US East (N. Virginia)";
            case "us-west-2" -> "US West (Oregon)";
            case "ap-south-1" -> "Asia Pacific (Mumbai)";
            case "eu-west-1" -> "EU (Ireland)";
            default -> region;
        };
    }
}
