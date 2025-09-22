package com.example.newcost.controller;

import com.example.newcost.model.*;
import com.example.newcost.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestBody;
import software.amazon.awssdk.services.computeoptimizer.model.InstanceRecommendation;
import software.amazon.awssdk.services.computeoptimizer.model.InstanceRecommendationOption;
import software.amazon.awssdk.services.ec2.model.Instance;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.*;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.regions.Region;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*")
@RestController
public class AwsController {

    private static final Logger logger = LoggerFactory.getLogger(AwsController.class);

    @Autowired private userservice userService;
    @Autowired private AwsCredentialService credentialService;
    @Autowired private AwsCostService awsCostService;
    @Autowired private Ec2Service ec2Service;
    @Autowired private S3Service s3Service;
    @Autowired private ComputeOptimizerService computeOptimizerService;
    @Autowired private Ec2Client ec2Client;
    @Autowired private RdsService rdsService;

    private final BedrockRuntimeClient bedrockRuntimeClient = BedrockRuntimeClient.builder()
            .region(Region.US_EAST_1)
            .build();

    private final BedrockAgentRuntimeClient bedrockAgentRuntimeClient = BedrockAgentRuntimeClient.builder()
            .region(Region.US_EAST_1)
            .build();

    // Validate accountId and region
    private boolean isValidAccount(String accountId) {
        return credentialService.getAllAccounts().stream()
                .anyMatch(acct -> acct.getAccountId().equals(accountId));
    }

    @GetMapping("/cost-data")
    public ResponseEntity<?> getCostData(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid AWS account or region");
        }

        try {
            LocalDate today = LocalDate.now();
            int selectedMonth = month != null ? month : today.getMonthValue();
            int selectedYear = year != null ? year : today.getYear();
            CostDataDTO costData = awsCostService.getCostData(selectedMonth, selectedYear, region);
            return ResponseEntity.ok(costData);
        } catch (Exception e) {
            logger.error("Error fetching cost data: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/instance")
    public ResponseEntity<?> getEc2InstanceRecommendations(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            Map<String, Double> priceCache = Map.of(
                    "t2.medium", 0.0464,
                    "t4g.medium", 0.0336,
                    "m5.large", 0.096,
                    "c5.xlarge", 0.17
            );

            List<InstanceRecommendation> recommendations = computeOptimizerService.getEc2InstanceRecommendations(region);
            List<Instance> ec2Instances = ec2Service.listInstances(region);

            List<InstanceRecommendationDTO> result = recommendations.stream()
                    .map(rec -> {
                        String instanceId = rec.instanceArn().substring(rec.instanceArn().lastIndexOf("/") + 1);
                        Instance matched = ec2Instances.stream().filter(i -> i.instanceId().equals(instanceId)).findFirst().orElse(null);
                        if (matched == null) return null;

                        String name = matched.tags().stream()
                                .filter(t -> t.key().equals("Name"))
                                .map(t -> t.value())
                                .findFirst()
                                .orElse("Unnamed");

                        String currentType = matched.instanceTypeAsString();
                        double currentPrice = computeOptimizerService.getOnDemandPrice(currentType, region);
                        if (currentPrice == 0.0 && priceCache.containsKey(currentType))
                            currentPrice = priceCache.get(currentType);

                        String recommendedType = "No recommendation";
                        double recommendedPrice = 0.0, savings = 0.0;

                        if (!rec.recommendationOptions().isEmpty()) {
                            InstanceRecommendationOption best = rec.recommendationOptions().stream()
                                    .min(Comparator.comparingDouble(InstanceRecommendationOption::performanceRisk))
                                    .orElse(null);
                            if (best != null) {
                                recommendedType = best.instanceType();
                                recommendedPrice = computeOptimizerService.getOnDemandPrice(recommendedType, region);
                                if (recommendedPrice == 0.0 && priceCache.containsKey(recommendedType))
                                    recommendedPrice = priceCache.get(recommendedType);
                                savings = (currentPrice - recommendedPrice) * 730;
                            }
                        }

                        return new InstanceRecommendationDTO(
                                instanceId, name, rec.findingAsString(), matched.state().nameAsString(),
                                currentType, currentPrice, recommendedType, recommendedPrice, savings, region
                        );
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("Error fetching EC2 recommendations: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/volumes")
    public ResponseEntity<?> getEbsVolumes(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            List<VolumeDTO> volumes = ec2Service.listEbsVolumes(region).stream()
                    .map(v -> new VolumeDTO(
                            v.volumeId(), String.valueOf(v.size()), v.stateAsString(),
                            v.attachments().isEmpty() ? "Detached" : v.attachments().get(0).stateAsString(),
                            v.volumeTypeAsString()))
                    .collect(Collectors.toList());
            return ResponseEntity.ok(volumes);
        } catch (Exception e) {
            logger.error("Error fetching EBS volumes: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/snapshots")
    public ResponseEntity<?> getEbsSnapshots(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            List<Map<String, Object>> snapshots = ec2Service.listEbsSnapshotsDetailedAsync(region).stream()
                    .map(CompletableFuture::join)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(snapshots);
        } catch (Exception e) {
            logger.error("Error fetching EBS snapshots: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/elastic-ips")
    public ResponseEntity<?> getElasticIps(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            List<ElasticIpDTO> list = ec2Service.listElasticIps(region).stream()
                    .map(ElasticIpDTO::new)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            logger.error("Error fetching Elastic IPs: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/buckets")
    public ResponseEntity<?> getS3Buckets(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            List<S3BucketDTO> list = s3Service.listBuckets();
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            logger.error("Error retrieving S3 buckets: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/rds-recommendations")
    public ResponseEntity<?> getRdsRecommendations(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid AWS account or region");
        }

        try {
            List<RdsRecommendationDTO> list = rdsService.getRdsRecommendations(region);
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            logger.error("Error retrieving RDS recommendations: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/saveebs")
    public List<Map<String, Object>> getEbsVolumeSavings(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) return List.of();
        return ec2Service.getVolumeSavingsSuggestionsAsync(region).stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList());
    }

    @GetMapping("/elastic-ip-savings")
    public List<Map<String, Object>> getElasticIpSavings(
            @RequestHeader("X-AWS-AccountId") String accountId,
            @RequestHeader("X-AWS-Region") String region) {
        if (!isValidAccount(accountId)) return List.of();
        return ec2Service.getElasticIpSavingsSuggestionsAsync(region).stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList());
    }

    @GetMapping("/help-desk")
    public ResponseEntity<String> getHelpDeskResponse(@RequestParam String query) {
        String modelId = "meta.llama3-70b-instruct-v1:0";
        String kbId = "KWG4S1N8IX";
        try {
            RetrieveAndGenerateRequest request = RetrieveAndGenerateRequest.builder()
                    .input(i -> i.text(query))
                    .retrieveAndGenerateConfiguration(cfg -> cfg
                            .type(RetrieveAndGenerateType.KNOWLEDGE_BASE)
                            .knowledgeBaseConfiguration(kb -> kb
                                    .knowledgeBaseId(kbId)
                                    .modelArn("arn:aws:bedrock:ap-south-1::foundation-model/" + modelId)))
                    .build();

            String response = bedrockAgentRuntimeClient.retrieveAndGenerate(request).output().text();
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Help desk error: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> registerUser(@RequestBody user user) {
        Map<String, String> res = new HashMap<>();
        if (user == null) {
            res.put("error", "Request body cannot be null");
            return ResponseEntity.badRequest().body(res);
        }
        if (userService.findByEmail(user.getEmail()) != null) {
            res.put("error", "Email already exists");
            return ResponseEntity.badRequest().body(res);
        }
        userService.registerUser(user);
        res.put("message", "User registered successfully");
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> loginUser(@RequestBody user user) {
        Map<String, String> res = new HashMap<>();
        if (user == null) {
            res.put("error", "Request body cannot be null");
            return ResponseEntity.badRequest().body(res);
        }
        user found = userService.findByEmail(user.getEmail());
        if (found == null || !user.getPassword().equals(found.getPassword())) {
            res.put("error", "Invalid email or password");
            return ResponseEntity.badRequest().body(res);
        }
        res.put("message", "Login successful");
        res.put("email", found.getEmail());
        res.put("name", found.getName());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/aws-credentials/save")
    public ResponseEntity<?> saveCredential(@RequestBody AwsCredentialsRequest credential) {
        return ResponseEntity.ok(credentialService.save(credential));
    }

    @GetMapping("/aws-credentials/accounts")
    public List<AwsCredentialsRequest> getAllAccounts() {
        return credentialService.getAllAccounts();
    }

    @GetMapping("/aws-credentials/{accountName}")
    public ResponseEntity<?> getByAccountName(@PathVariable String accountName) {
        return credentialService.getByAccountName(accountName)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/aws-credentials/{accountName}")
    public ResponseEntity<Map<String, String>> deleteByAccountName(@PathVariable String accountName) {
        Optional<AwsCredentialsRequest> optional = credentialService.getByAccountName(accountName);
        if (optional.isPresent()) {
            credentialService.deleteByAccountName(accountName);
            return ResponseEntity.ok(Map.of("message", "Deleted successfully"));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Account not found"));
        }
    }

    @PostMapping("/validate")
    public ResponseEntity<?> validateInstanceRole(@RequestBody AwsCredentialsRequest req) {
        try {
            Ec2Client.builder().region(Region.of(req.getRegion())).build().describeRegions();
            return ResponseEntity.ok(Map.of("message", "EC2 instance role is valid"));
        } catch (Exception e) {
            logger.error("Validation failed: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid EC2 instance role: " + e.getMessage());
        }
    }
}