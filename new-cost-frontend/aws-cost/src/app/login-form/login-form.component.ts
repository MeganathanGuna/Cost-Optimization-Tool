
import { Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AwsService } from 'src/app/services/aws.service';

@Component({
  selector: 'app-login-form',
  templateUrl: './login-form.component.html',
  styleUrls: ['./login-form.component.css']
})
export class LoginFormComponent {
  loginForm: FormGroup;
  isLoading = false;
  hide = true;
  errorMessage = '';
  regions = [
  { value: 'us-east-1', label: 'US East (N. Virginia)' },
  { value: 'us-east-2', label: 'US East (Ohio)' },
  { value: 'us-west-1', label: 'US West (N. California)' },
  { value: 'us-west-2', label: 'US West (Oregon)' },
  { value: 'af-south-1', label: 'Africa (Cape Town)' },
  { value: 'ap-east-1', label: 'Asia Pacific (Hong Kong)' },
  { value: 'ap-south-1', label: 'Asia Pacific (Mumbai)' },
  { value: 'ap-south-2', label: 'Asia Pacific (Hyderabad)' },
  { value: 'ap-southeast-1', label: 'Asia Pacific (Singapore)' },
  { value: 'ap-southeast-2', label: 'Asia Pacific (Sydney)' },
  { value: 'ap-southeast-3', label: 'Asia Pacific (Jakarta)' },
  { value: 'ap-southeast-4', label: 'Asia Pacific (Melbourne)' },
  { value: 'ap-northeast-1', label: 'Asia Pacific (Tokyo)' },
  { value: 'ap-northeast-2', label: 'Asia Pacific (Seoul)' },
  { value: 'ap-northeast-3', label: 'Asia Pacific (Osaka)' },
  { value: 'ca-central-1', label: 'Canada (Central)' },
  { value: 'ca-west-1', label: 'Canada West (Calgary)' },
  { value: 'eu-central-1', label: 'Europe (Frankfurt)' },
  { value: 'eu-central-2', label: 'Europe (Zurich)' },
  { value: 'eu-west-1', label: 'Europe (Ireland)' },
  { value: 'eu-west-2', label: 'Europe (London)' },
  { value: 'eu-west-3', label: 'Europe (Paris)' },
  { value: 'eu-north-1', label: 'Europe (Stockholm)' },
  { value: 'eu-south-1', label: 'Europe (Milan)' },
  { value: 'eu-south-2', label: 'Europe (Spain)' },
  { value: 'me-south-1', label: 'Middle East (Bahrain)' },
  { value: 'me-central-1', label: 'Middle East (UAE)' },
  { value: 'sa-east-1', label: 'South America (São Paulo)' },
  { value: 'il-central-1', label: 'Israel (Tel Aviv)' }
];


  constructor(
    private fb: FormBuilder,
    private awsService: AwsService,
    private router: Router
  ) {
    this.loginForm = this.fb.group({
      accountName: ['', [Validators.required, Validators.minLength(3)]],
      accountId: ['', [Validators.required, Validators.pattern(/^\d{12}$/)]], // 12-digit AWS Account ID
      region: ['', Validators.required],
       roleArn: ['', [
    Validators.required,
    Validators.pattern(/^arn:aws:iam::\d{12}:role\/[a-zA-Z_0-9+=,.@\-_/]+$/)
  ]]
    });
  }

  onSubmit() {
    if (this.loginForm.valid) {
      this.isLoading = true;
      this.errorMessage = '';
      
      const credentials = {
        accountName: this.loginForm.value.accountName,
        accountId: this.loginForm.value.accountId,
        region: this.loginForm.value.region,
        roleArn: this.loginForm.value.roleArn
      };

      this.awsService.validateCredentials(credentials).subscribe({
        next: () => {
          this.awsService.setCredentials(credentials);
          // ✅ Store account ID in localStorage
          localStorage.setItem('accountName', credentials.accountName);
          localStorage.setItem('accountId', credentials.accountId); // Store account ID
          this.isLoading = false;
          this.awsService.saveAwsCredentials(credentials).subscribe(() => {
          this.router.navigate(['/dashboard']);
          });
        },
        error: (err) => {
          this.isLoading = false;
          this.errorMessage = err.error?.message || 'Invalid AWS credentials. Please check and try again.';
          console.error('AWS validation error:', err);
        }
      });
    }
  }

} 

