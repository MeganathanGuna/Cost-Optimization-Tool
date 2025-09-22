import { Component, OnInit, OnDestroy } from '@angular/core';
import { AwsService } from '../../services/aws.service';
import { FormControl } from '@angular/forms';
import { ChartConfiguration, ChartData, ChartType } from 'chart.js';
import { forkJoin } from 'rxjs';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription } from 'rxjs';

interface CostData {
  estimatedGrandTotal: string;
  highestRegionSpend: string;
  highestRegionName: string;
  highestServiceSpend: string;
  highestServiceName: string;
}

@Component({
  selector: 'app-dashboard',
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css']
})
export class DashboardComponent implements OnInit, OnDestroy {
  messages: { user: string, bot: string }[] = [];
  userInput: string = '';
  region: string = '';
  regionSubscription!: Subscription;
  costData: CostData | null = null;
  isLoading = true;
  errorMessage: string | null = null;
  currentYear = new Date().getFullYear();
  totalSavings: number = 0;
  private timeInterval: any;
  showChat: boolean = false;

  months = [
    { value: 1, name: 'January' },
    { value: 2, name: 'February' },
    { value: 3, name: 'March' },
    { value: 4, name: 'April' },
    { value: 5, name: 'May' },
    { value: 6, name: 'June' },
    { value: 7, name: 'July' },
    { value: 8, name: 'August' },
    { value: 9, name: 'September' },
    { value: 10, name: 'October' },
    { value: 11, name: 'November' },
    { value: 12, name: 'December' }
  ];
  


  recommendations: {
    type: string;
    count: number;
    savings: number;
  }[] = [];

  selectedMonth = new FormControl(new Date().getMonth() + 1);
  selectedYear = new FormControl(this.currentYear);
  years = [this.currentYear - 1, this.currentYear, this.currentYear + 1];

  constructor(private awsService: AwsService, private router: Router) {
    this.messages.push({ user: '', bot: 'Welcome to Ilios Help Desk! Ask about costs, snapshots, or savings.' });
  }

  ngOnInit(): void {
  // Don't call loadCostData() and loadSavingsData() immediately
  this.regionSubscription = this.awsService.region$.subscribe(updatedRegion => {
    console.log('Region updated to:', updatedRegion);
    this.region = updatedRegion;
    this.loadCostData();       // ✅ Now uses latest region
    this.loadSavingsData();    // ✅
  });

  // Fire region event once manually so subscriber triggers immediately
  const currentRegion = this.awsService.getRegion();
  this.awsService.setCredentials({ ...this.awsService.getCredentials(), region: currentRegion });

  this.selectedMonth.valueChanges.subscribe(() => {
    this.loadCostData();
    this.loadSavingsData();
  });

  this.selectedYear.valueChanges.subscribe(() => {
    this.loadCostData();
    this.loadSavingsData();
  });
}


  ngOnDestroy(): void {
    if (this.timeInterval) clearInterval(this.timeInterval);
  }

  toggleChat() {
    this.showChat = !this.showChat;
  }

  closeChat(event: MouseEvent) {
    event.stopPropagation();
    this.showChat = false;
  }

  loadCostData(): void {
    this.isLoading = true;
    this.errorMessage = null;

    const month = this.selectedMonth.value!;
    const year = this.selectedYear.value!;

    this.awsService.getCostData(month, year).subscribe({
      next: (data) => {
        this.costData = {
          estimatedGrandTotal: this.formatToMatchAWS(data.estimatedGrandTotal),
          highestRegionSpend: this.formatToMatchAWS(data.highestRegionSpend),
          highestRegionName: data.highestRegionName,
          highestServiceSpend: this.formatToMatchAWS(data.highestServiceSpend),
          highestServiceName: data.highestServiceName
        };
        this.isLoading = false;
      },
      error: () => {
        this.errorMessage = 'Failed to load cost data. Please try again later.';
        this.isLoading = false;
      }
    });
  }

  



  loadSavingsData(): void {
    forkJoin({
      ec2: this.awsService.getInstanceRecommendations(),
      ebs: this.awsService.getVolumeSavings(),
      eip: this.awsService.getElasticIpSavings(),
      s3: this.awsService.getBuckets(),
      rds: this.awsService.getRdsRecommendations()
    }).subscribe({
      next: (savings) => {
        const ec2 = Array.isArray(savings.ec2) ? savings.ec2 : [];
        const ec2Count = ec2.length;
        const ec2Savings = ec2.reduce((sum, inst) => sum + (parseFloat(inst.estimatedMonthlySavings || '0')), 0);

        const ebsCount = savings.ebs.length;
        const ebsSavings = savings.ebs.reduce((sum, vol) => sum + parseFloat(vol.PotentialSavingsUSD || '0'), 0);

        const eipCount = savings.eip.length;
        const eipSavings = savings.eip.reduce((sum, ip) => sum + parseFloat(ip.PotentialSavingsUSD || '0'), 0);

        const s3Count = savings.s3.length;
        const s3Savings = savings.s3.reduce((sum, bucket) => {
          const raw = (bucket.estimated_savings || '').replace('$', '');
          return sum + parseFloat(raw || '0');
        }, 0);

        const rdsCount = savings.rds.length;
        const rdsSavings = savings.rds.reduce((sum, rds) => {
          const currentPrice = parseFloat(rds.currentOndemandPrice || '0');
          const recommendedPrice = parseFloat(rds.recommendedOndemandPrice || '0');
          return sum + Math.max(0, currentPrice - recommendedPrice);
        }, 0);

        this.recommendations = [
          { type: 'EC2 Instances', count: ec2Count, savings: ec2Savings },
          { type: 'EBS Volumes', count: ebsCount, savings: ebsSavings },
          { type: 'Elastic IPs', count: eipCount, savings: eipSavings },
          { type: 'S3 Storage', count: s3Count, savings: s3Savings },
          { type: 'RDS Instances', count: rdsCount, savings: rdsSavings }
        ];

        this.totalSavings = this.recommendations.reduce((sum, rec) => sum + rec.savings, 0);

        this.savingsChartData = {
          labels: this.recommendations.map(r => r.type),
          datasets: [{
            label: 'Potential Monthly Savings',
            data: this.recommendations.map(r => parseFloat(r.savings.toFixed(2))),
            backgroundColor: [
              'rgba(75, 192, 192, 0.7)',
              'rgba(54, 162, 235, 0.7)',
              'rgba(255, 159, 64, 0.7)',
              'rgba(153, 102, 255, 0.7)',
              'rgba(255, 99, 132, 0.7)'
            ],
            borderColor: [
              'rgba(75, 192, 192, 1)',
              'rgba(54, 162, 235, 1)',
              'rgba(255, 159, 64, 1)',
              'rgba(153, 102, 255, 1)',
              'rgba(255, 99, 132, 1)'
            ],
            borderWidth: 1
          }]
        };

        const utilizationCounts = {
          OPTIMIZED: 0,
          UNDERUTILIZED: 0,
          OVERPROVISIONED: 0
        };

        ec2.forEach((instance: any) => {
          const finding = instance.finding?.toUpperCase() || '';
          if (finding in utilizationCounts) utilizationCounts[finding as keyof typeof utilizationCounts]++;
        });

        savings.rds.forEach((rds: any) => {
          const finding = rds.finding?.toUpperCase() || '';
          if (finding.includes('UNDERUTILIZED')) utilizationCounts.UNDERUTILIZED++;
          else if (finding.includes('OPTIMIZED')) utilizationCounts.OPTIMIZED++;
          else if (finding.includes('OVERPROVISIONED')) utilizationCounts.OVERPROVISIONED++;
        });

        this.utilizationChartData = {
          labels: ['Optimized', 'Underutilized', 'Overprovisioned'],
          datasets: [{
            data: [
              utilizationCounts.OPTIMIZED,
              utilizationCounts.UNDERUTILIZED,
              utilizationCounts.OVERPROVISIONED
            ],
            backgroundColor: [
              'rgba(75, 192, 192, 0.7)',
              'rgba(255, 99, 132, 0.7)',
              'rgba(255, 205, 86, 0.7)'
            ],
            hoverOffset: 4
          }]
        };
      },
      error: (err) => console.error('Savings fetch failed:', err)
    });
  }

  formatCurrency(value: string | number): string {
    if (!value) return '$0.00';
    return `$${parseFloat(value.toString()).toFixed(2)}`;
  }

  private formatToMatchAWS(value: string): string {
    const num = parseFloat(value);
    return (Math.round(num * 100) / 100).toFixed(2);
  }

  isCurrentMonthSelected(): boolean {
    const today = new Date();
    return (
      this.selectedMonth.value === today.getMonth() + 1 &&
      this.selectedYear.value === today.getFullYear()
    );
  }

  public savingsChartOptions: ChartConfiguration['options'] = {
    responsive: true,
    plugins: {
      legend: {
        position: 'top'
      },
      tooltip: {
        callbacks: {
          label: (context) => `$${context.parsed.y.toLocaleString()} potential savings`
        }
      }
    },
    scales: {
      y: {
        beginAtZero: true,
        ticks: {
          callback: (value) => '$' + value
        }
      }
    }
  };

  public savingsChartData: ChartData<'bar'> = {
    labels: [],
    datasets: []
  };

  public savingsChartType: ChartType = 'bar';

  public utilizationChartOptions: ChartConfiguration['options'] = {
    responsive: true,
    plugins: {
      legend: {
        position: 'top'
      }
    }
  };

  public utilizationChartData: ChartData<'doughnut'> = {
    labels: ['Underutilized', 'Optimized', 'Overprovisioned'],
    datasets: [
      {
        data: [0, 0, 0],
        backgroundColor: [
          'rgba(255, 99, 132, 0.7)',
          'rgba(75, 192, 192, 0.7)',
          'rgba(255, 205, 86, 0.7)'
        ],
        hoverOffset: 4
      }
    ]
  };

  public utilizationChartType: ChartType = 'doughnut';

  sendMessage(): void {
    if (!this.userInput.trim()) return;

    this.messages.push({ user: this.userInput, bot: '' });

    this.awsService.getHelpDeskResponse(this.userInput).subscribe({
      next: (response: string) => {
        this.messages[this.messages.length - 1].bot = response;
      },
      error: (error: HttpErrorResponse) => {
        console.error('Help Desk Error:', error);
        this.messages[this.messages.length - 1].bot = 'Error: Unable to process your request.';
      }
    });

    this.userInput = '';
  }
}
