import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { AwsService } from 'src/app/services/aws.service';

// ✅ Define the interface for stored AWS accounts
interface AwsAccount {
  accountName: string;
  region?: string;
}

@Component({
  selector: 'app-login',
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.css']
})
export class LoginComponent implements OnInit {
  selectedProvider = 'AWS';
  storedAccounts: AwsAccount[] = [];
  showLoginForm = false;

  constructor(private awsService: AwsService, private router: Router) {}

  ngOnInit(): void {
    this.onProviderChange(this.selectedProvider);
  }

  onProviderChange(provider: string): void {
    this.showLoginForm = false;
    if (provider === 'AWS') {
      this.awsService.getStoredAwsAccounts().subscribe((accounts: AwsAccount[]) => {
        this.storedAccounts = accounts;
      });
    } else {
      this.storedAccounts = [];
    }
  }

  onAccountSelect(account: AwsAccount | string): void {
    if (account === 'add-new') {
      this.showLoginForm = true;
    } else {
      // account is an AwsAccount object
      const selectedAccount = account as AwsAccount;
      this.awsService.getAwsCredentialsByAccount(selectedAccount.accountName).subscribe(credentials => {
        this.awsService.setCredentials(credentials);
        localStorage.setItem('accountName', selectedAccount.accountName);
        this.router.navigate(['/dashboard']);
      });
    }
  }

  deleteAccount(accountName: string): void {
  if (confirm(`Are you sure you want to delete AWS account "${accountName}"?`)) {
    this.awsService.deleteAwsAccount(accountName).subscribe(() => {
      this.storedAccounts = this.storedAccounts.filter(acc => acc.accountName !== accountName);
    });
  }
}

logout(): void {
    localStorage.removeItem('accountName');
    this.router.navigate(['/firstlogin']);
  }

}
