package com.example.newcost.config;

import com.amazonaws.services.costexplorer.AWSCostExplorer;
import com.amazonaws.services.costexplorer.AWSCostExplorerClientBuilder;
import com.example.newcost.awscontext.AwsRequestContext;
import com.example.newcost.awscontext.StsCredentialProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.annotation.RequestScope;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.computeoptimizer.ComputeOptimizerClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.pricing.PricingClient;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class AwsConfig {

    @Bean
    @RequestScope
    public Ec2Client ec2Client(AwsRequestContext context, StsCredentialProvider stsCredentialProvider) {
        return Ec2Client.builder()
                .region(Region.of(context.getRegion()))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public S3Client s3Client(AwsRequestContext context, StsCredentialProvider stsCredentialProvider) {
        return S3Client.builder()
                .region(Region.of(context.getRegion()))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public ComputeOptimizerClient computeOptimizerClient(AwsRequestContext context, StsCredentialProvider stsCredentialProvider) {
        return ComputeOptimizerClient.builder()
                .region(Region.of(context.getRegion()))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public CloudWatchClient cloudWatchClient(AwsRequestContext context, StsCredentialProvider stsCredentialProvider) {
        return CloudWatchClient.builder()
                .region(Region.of(context.getRegion()))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public PricingClient pricingClient(StsCredentialProvider stsCredentialProvider) {
        return PricingClient.builder()
                .region(Region.AP_SOUTH_1)
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public RdsClient rdsClient(AwsRequestContext context, StsCredentialProvider stsCredentialProvider) {
        return RdsClient.builder()
                .region(Region.of(context.getRegion()))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())  // 🔄 Changed
                .build();
    }

    @Bean
    @RequestScope
    public AWSCostExplorer awsCostExplorer(AwsRequestContext context) {
        return AWSCostExplorerClientBuilder.standard()
                .withRegion(context.getRegion())
                .withCredentials(com.amazonaws.auth.DefaultAWSCredentialsProviderChain.getInstance()) // You may change this
                .build();
    }
}

