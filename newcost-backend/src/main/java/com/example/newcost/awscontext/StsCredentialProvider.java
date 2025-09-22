package com.example.newcost.awscontext;

import com.amazonaws.auth.BasicSessionCredentials;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.Credentials;

@Component
@RequestScope
public class StsCredentialProvider {

    private final AwsRequestContext context;
    private final Credentials stsCredentials;

    public StsCredentialProvider(AwsRequestContext context) {
        this.context = context;

        try {
            this.stsCredentials = assumeRole();
        } catch (Exception e) {
            System.err.println("❌ Failed to assume role for account: " + context.getAccountName());
            System.err.println("Region: " + context.getRegion());
            System.err.println("RoleArn: " + context.getRoleArn());
            e.printStackTrace();  // Log full stack trace to see exact AWS error
            throw new RuntimeException("Failed to assume role in StsCredentialProvider", e);
        }
    }

    // === AWS SDK v2 Credentials ===
    public AwsCredentialsProvider getSdkV2CredentialsProvider() {
        AwsSessionCredentials sessionCredentials = AwsSessionCredentials.create(
                stsCredentials.accessKeyId(),
                stsCredentials.secretAccessKey(),
                stsCredentials.sessionToken()
        );
        return StaticCredentialsProvider.create(sessionCredentials);
    }

    // === AWS SDK v1 Credentials ===
    public BasicSessionCredentials getSdkV1Credentials() {
        return new BasicSessionCredentials(
                stsCredentials.accessKeyId(),
                stsCredentials.secretAccessKey(),
                stsCredentials.sessionToken()
        );
    }

    // === Assume Role using STS ===
    private Credentials assumeRole() {
        String roleArn = context.getRoleArn();

        if (roleArn == null || roleArn.isBlank()) {
            throw new IllegalStateException("Missing role ARN for account: " + context.getAccountName());
        }

        StsClient stsClient = StsClient.builder()
                .region(Region.of(context.getRegion()))
                .build();

        String sessionName = "session-" + context.getAccountName();

        AssumeRoleRequest request = AssumeRoleRequest.builder()
                .roleArn(roleArn)
                .roleSessionName(sessionName)
                .build();

        AssumeRoleResponse response = stsClient.assumeRole(request);

        return response.credentials();
    }
}
