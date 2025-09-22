package com.example.newcost.service;

import com.example.newcost.awscontext.AwsRequestContext;
import com.example.newcost.awscontext.StsCredentialProvider;
import com.example.newcost.model.S3BucketDTO;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class S3Service {

    private final ObjectFactory<AwsRequestContext> contextFactory;
    private final StsCredentialProvider stsCredentialProvider;

    public S3Service(ObjectFactory<AwsRequestContext> contextFactory,
                     StsCredentialProvider stsCredentialProvider) {
        this.contextFactory = contextFactory;
        this.stsCredentialProvider = stsCredentialProvider;
    }

    public List<S3BucketDTO> listBuckets() {
        AwsRequestContext context = contextFactory.getObject();
        String defaultRegion = context.getRegion();
        AwsCredentialsProvider creds = stsCredentialProvider.getSdkV2CredentialsProvider();

        S3Client baseClient = buildS3Client(defaultRegion, creds);

        ListBucketsRequest request = ListBucketsRequest.builder().build();
        ListBucketsResponse response = baseClient.listBuckets(request);

        return response.buckets().parallelStream()
                .map(bucket -> {
                    try {
                        String bucketRegion = getBucketRegion(baseClient, bucket.name());
                        S3Client regionClient = buildS3Client(bucketRegion, creds);
                        long sizeInBytes = getBucketSizeInBytes(regionClient, bucket.name());
                        String bucketType = getBucketType(regionClient, bucket.name());
                        String recommendation = getBucketRecommendation(bucketType, sizeInBytes);
                        String estimatedSavings = estimateMonthlySavings(bucketType, sizeInBytes);

                        return new S3BucketDTO(
                                bucket.name(),
                                formatStorageSize(sizeInBytes),
                                bucketType,
                                bucketRegion,
                                recommendation,
                                estimatedSavings
                        );
                    } catch (Exception e) {
                        return new S3BucketDTO(bucket.name(), "Error", "Unknown", "Unknown", "Failed to retrieve data", "$0.00");
                    }
                })
                .collect(Collectors.toList());
    }

    private S3Client buildS3Client(String region, AwsCredentialsProvider creds) {
        return S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(creds)
                .build();
    }

    private String getBucketRegion(S3Client baseClient, String bucketName) {
        try {
            GetBucketLocationResponse response = baseClient.getBucketLocation(
                    GetBucketLocationRequest.builder().bucket(bucketName).build());

            String regionCode = response.locationConstraintAsString();
            if (regionCode == null || regionCode.isEmpty()) {
                return "us-east-1";
            } else if ("EU".equalsIgnoreCase(regionCode)) {
                return "eu-west-1";
            } else {
                return regionCode;
            }
        } catch (S3Exception e) {
            throw new RuntimeException("Failed to fetch bucket region: " + e.awsErrorDetails().errorMessage(), e);
        }
    }

    private String getBucketType(S3Client s3Client, String bucketName) {
        try {
            ListObjectsV2Request request = ListObjectsV2Request.builder()
                    .bucket(bucketName)
                    .maxKeys(1)
                    .build();
            ListObjectsV2Response response = s3Client.listObjectsV2(request);

            if (!response.contents().isEmpty()) {
                return response.contents().get(0).storageClassAsString();
            }
        } catch (Exception ignored) {
        }
        return "STANDARD";
    }

    private long getBucketSizeInBytes(S3Client s3Client, String bucketName) {
        long totalSize = 0;
        String continuationToken = null;
        do {
            ListObjectsV2Request request = ListObjectsV2Request.builder()
                    .bucket(bucketName)
                    .continuationToken(continuationToken)
                    .build();

            ListObjectsV2Response response = s3Client.listObjectsV2(request);

            totalSize += response.contents().stream()
                    .mapToLong(S3Object::size)
                    .sum();

            continuationToken = response.nextContinuationToken();
        } while (continuationToken != null);
        return totalSize;
    }

    private String getBucketRecommendation(String bucketType, long sizeInBytes) {
        if ("STANDARD".equals(bucketType)) {
            if (sizeInBytes > 1_000_000_000) {
                return "Consider moving to Intelligent-Tiering for cost savings";
            } else if (sizeInBytes > 100_000_000) {
                return "Consider Standard-IA for infrequently accessed data";
            }
        }
        return "No recommendation";
    }

    private String estimateMonthlySavings(String storageClass, long sizeInBytes) {
        double standardRate = 0.023;
        double intelligentTieringRate = 0.0125;
        double standardIARate = 0.0125;
        double sizeInGB = sizeInBytes / (1024.0 * 1024.0 * 1024.0);
        double currentCost = sizeInGB * standardRate;
        double estimatedCost = currentCost;

        if ("STANDARD".equals(storageClass)) {
            if (sizeInBytes > 1_000_000_000) {
                estimatedCost = sizeInGB * intelligentTieringRate;
            } else if (sizeInBytes > 100_000_000) {
                estimatedCost = sizeInGB * standardIARate;
            }
        }

        double savings = currentCost - estimatedCost;
        return savings > 0 ? String.format("$%.2f", savings) : "$0.00";
    }

    private String formatStorageSize(long sizeInBytes) {
        if (sizeInBytes < 1024) {
            return String.format("%d Bytes", sizeInBytes);
        } else if (sizeInBytes < 1024 * 1024) {
            return String.format("%.2f KB", sizeInBytes / 1024.0);
        } else if (sizeInBytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", sizeInBytes / (1024.0 * 1024.0));
        } else {
            return String.format("%.2f GB", sizeInBytes / (1024.0 * 1024.0 * 1024.0));
        }
    }
}
