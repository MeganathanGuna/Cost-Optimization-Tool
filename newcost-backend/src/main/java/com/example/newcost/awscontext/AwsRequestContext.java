package com.example.newcost.awscontext;

import com.example.newcost.model.AwsCredentialsRequest;
import com.example.newcost.repo.acctrepo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component
@RequestScope
public class AwsRequestContext {

    private final String region;
    private final String accountName;
    private final String accountId;
    private final String roleArn;

    public AwsRequestContext(
            HttpServletRequest request,
            acctrepo repository,
            @Value("${aws.defaultRegion:ap-south-1}") String defaultRegion) {

        this.region = getOrDefault(request.getHeader("X-AWS-Region"), defaultRegion);
        this.accountId = request.getHeader("X-AWS-AccountId");

        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("Missing X-AWS-AccountId in request headers");
        }

        AwsCredentialsRequest creds = repository
                .findByAccountId(accountId)
                .orElseThrow(() -> new IllegalStateException("Account not found: " + accountId));

        this.accountName = creds.getAccountName();  // fetched from DB, not frontend
        this.roleArn = creds.getRoleArn();
    }

    private String getOrDefault(String value, String defaultValue) {
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }

    public String getRegion() {
        return region;
    }

    public String getAccountName() {
        return accountName;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getRoleArn() {
        return roleArn;
    }
}
