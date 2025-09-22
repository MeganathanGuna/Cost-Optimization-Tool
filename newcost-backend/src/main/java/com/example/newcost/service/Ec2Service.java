package com.example.newcost.service;

import com.example.newcost.awscontext.StsCredentialProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.*;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.ec2.model.*;
import software.amazon.awssdk.services.ec2.model.Tag;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class Ec2Service {

    private static final Logger log = LoggerFactory.getLogger(Ec2Service.class);

    @Autowired
    private StsCredentialProvider stsCredentialProvider;

    public List<Volume> listEbsVolumes(String region) {
        try (Ec2Client ec2 = Ec2Client.builder()
                .region(Region.of(region))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())
                .build()) {
            return ec2.describeVolumes().volumes();
        }
    }

    public List<Instance> listInstances(String region) {
        try (Ec2Client ec2 = Ec2Client.builder()
                .region(Region.of(region))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())
                .build()) {
            DescribeInstancesResponse response = ec2.describeInstances();
            return response.reservations().stream()
                    .flatMap(r -> r.instances().stream())
                    .collect(Collectors.toList());
        }
    }

    public List<Address> listElasticIps(String region) {
        try (Ec2Client ec2 = Ec2Client.builder()
                .region(Region.of(region))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())
                .build()) {
            return ec2.describeAddresses().addresses();
        }
    }

    public List<CompletableFuture<Map<String, Object>>> listEbsSnapshotsDetailedAsync(String region) {
        try (Ec2Client ec2 = Ec2Client.builder()
                .region(Region.of(region))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())
                .build()) {

            DescribeSnapshotsRequest request = DescribeSnapshotsRequest.builder().ownerIds("self").build();
            DescribeSnapshotsResponse response = ec2.describeSnapshots(request);

            return response.snapshots().stream()
                    .map(snapshot -> CompletableFuture.supplyAsync(() -> {
                        Map<String, Object> snapshotDetails = new HashMap<>();
                        String name = snapshot.tags().stream()
                                .filter(tag -> tag.key().equalsIgnoreCase("Name"))
                                .map(Tag::value)
                                .findFirst().orElse("N/A");

                        snapshotDetails.put("Name", name);
                        snapshotDetails.put("SnapshotId", snapshot.snapshotId());
                        snapshotDetails.put("VolumeSizeGB", snapshot.volumeSize());
                        snapshotDetails.put("StorageTier", snapshot.storageTierAsString());
                        snapshotDetails.put("Status", snapshot.stateAsString());
                        snapshotDetails.put("StartTime", snapshot.startTime());

                        double used = getSnapshotStorageUsage(snapshot.snapshotId(), region);
                        snapshotDetails.put("StorageUsedGB", used);

                        return snapshotDetails;
                    }))
                    .collect(Collectors.toList());
        }
    }

    private double getSnapshotStorageUsage(String snapshotId, String region) {
        try (CloudWatchClient cloudWatch = CloudWatchClient.builder()
                .region(Region.of(region))
                .credentialsProvider(stsCredentialProvider.getSdkV2CredentialsProvider())
                .build()) {

            Instant end = Instant.now();
            Instant start = end.minus(24, ChronoUnit.HOURS);

            GetMetricStatisticsRequest request = GetMetricStatisticsRequest.builder()
                    .namespace("AWS/EBS")
                    .metricName("SnapshotStorageUsed")
                    .dimensions(Dimension.builder()
                            .name("SnapshotId")
                            .value(snapshotId)
                            .build())
                    .startTime(start)
                    .endTime(end)
                    .period(3600)
                    .statistics(Statistic.AVERAGE)
                    .build();

            GetMetricStatisticsResponse response = cloudWatch.getMetricStatistics(request);
            return response.datapoints().stream()
                    .max(Comparator.comparing(Datapoint::timestamp))
                    .map(dp -> dp.average() / (1024 * 1024 * 1024)) // bytes to GB
                    .orElse(-1.0);
        } catch (Exception e) {
            log.error("CloudWatch failed for snapshot {}: {}", snapshotId, e.getMessage(), e);
            return -1.0;
        }
    }

    public List<CompletableFuture<Map<String, Object>>> getVolumeSavingsSuggestionsAsync(String region) {
        List<Volume> volumes = listEbsVolumes(region);

        Map<String, Double> pricing = Map.of(
                "gp2", 0.10,
                "gp3", 0.08,
                "io1", 0.125,
                "io2", 0.125,
                "sc1", 0.025,
                "st1", 0.045,
                "standard", 0.05
        );

        return volumes.stream()
                .map(volume -> CompletableFuture.supplyAsync(() -> {
                    Map<String, Object> suggestion = new HashMap<>();

                    String volumeId = volume.volumeId();
                    String type = volume.volumeTypeAsString();
                    int size = volume.size();
                    boolean isAttached = !volume.attachments().isEmpty();

                    double cost = pricing.getOrDefault(type, 0.10) * size;

                    suggestion.put("VolumeId", volumeId);
                    suggestion.put("SizeGB", size);
                    suggestion.put("VolumeType", type);
                    suggestion.put("MonthlyCostUSD", String.format("%.2f", cost));

                    if (!isAttached) {
                        suggestion.put("Reason", "Unattached EBS volume — consider deleting or snapshotting.");
                        suggestion.put("PotentialSavingsUSD", String.format("%.2f", cost));
                    } else if (type.equalsIgnoreCase("gp2")) {
                        double gp3Cost = pricing.get("gp3") * size;
                        double savings = cost - gp3Cost;
                        suggestion.put("Reason", "Migrate from gp2 to gp3 for cost savings.");
                        suggestion.put("PotentialSavingsUSD", String.format("%.2f", savings));
                    } else {
                        suggestion.put("Reason", "No major savings opportunity detected.");
                        suggestion.put("PotentialSavingsUSD", "0.00");
                    }

                    return suggestion;
                }))
                .collect(Collectors.toList());
    }

    public List<CompletableFuture<Map<String, Object>>> getElasticIpSavingsSuggestionsAsync(String region) {
        List<Address> addresses = listElasticIps(region);
        double monthlyIdleIpCost = 0.005 * 24 * 30; // $0.005/hour

        return addresses.stream()
                .map(address -> CompletableFuture.supplyAsync(() -> {
                    Map<String, Object> suggestion = new HashMap<>();

                    String ip = address.publicIp();
                    String assocId = address.associationId();

                    suggestion.put("PublicIp", ip);
                    suggestion.put("AssociationId", assocId != null ? assocId : "None");

                    if (assocId == null || assocId.isEmpty()) {
                        suggestion.put("Reason", "Unassociated Elastic IP — you can release it.");
                        suggestion.put("PotentialSavingsUSD", String.format("%.2f", monthlyIdleIpCost));
                    } else {
                        suggestion.put("Reason", "Elastic IP in use — no savings opportunity.");
                        suggestion.put("PotentialSavingsUSD", "0.00");
                    }

                    return suggestion;
                }))
                .collect(Collectors.toList());
    }
}
