package com.example.newcost.service;
import com.example.newcost.model.AwsCredentialsRequest;
import com.example.newcost.repo.acctrepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;
@Service
public class AwsCredentialService {
    @Autowired
    private acctrepo repository;
    public AwsCredentialsRequest save(AwsCredentialsRequest credential) {
        return repository.save(credential);
    }
    public List<AwsCredentialsRequest> getAllAccounts() {
        return repository.findAll();
    }
    public Optional<AwsCredentialsRequest> getByAccountName(String name) {
        return repository.findByAccountName(name);
    }
    public Optional<AwsCredentialsRequest> getByAccountId(String accountId) {
        return repository.findByAccountId(accountId);
    }
    public Optional<AwsCredentialsRequest> getByAccountIdAndRegion(String accountId, String region) {
        return repository.findByAccountIdAndRegion(accountId, region);
    }

    @Transactional
    public void deleteByAccountName(String accountName) {
        repository.deleteByAccountName(accountName);
    }
}
