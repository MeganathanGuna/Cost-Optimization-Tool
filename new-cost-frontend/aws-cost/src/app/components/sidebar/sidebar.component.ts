import { Component, OnInit, OnDestroy } from '@angular/core';
import { Router } from '@angular/router';
import { AwsService } from 'src/app/services/aws.service';

@Component({
  selector: 'app-sidebar',
  templateUrl: './sidebar.component.html',
  styleUrls: ['./sidebar.component.css']
})
export class SidebarComponent implements OnInit, OnDestroy {
  accountName: string | null = '';
  currentTime: Date = new Date();
  private timeInterval: any;
  region: string = '';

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
  
  selectedRegion: string = '';

  constructor(private router: Router, private awsService: AwsService) {}

  ngOnInit(): void {
    this.accountName = localStorage.getItem('accountName');
    this.selectedRegion = this.awsService.getRegion(); // 👈 prefill from session
    this.updateTime();
    this.timeInterval = setInterval(() => this.updateTime(), 1000);
  }
  

  ngOnDestroy(): void {
    if (this.timeInterval) {
      clearInterval(this.timeInterval);
    }
  }

  onRegionChange(): void {
  const accountName = this.accountName;

  if (!accountName) return;

  this.awsService.getAwsCredentialsByAccount(accountName).subscribe({
    next: (creds) => {
      const updatedCreds = {
        ...creds, // includes accountId, accountName, region
        region: this.selectedRegion // overwrite region with new one
      };
      this.awsService.setCredentials(updatedCreds);
    },
    error: (err) => {
      console.error('Failed to fetch updated credentials:', err);
    }
  });
}




  updateTime(): void {
    this.currentTime = new Date();
  }

  logout(): void {
    localStorage.removeItem('accountName');
    this.router.navigate(['/login']);
  }
}
