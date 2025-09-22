import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from '../../services/aws.service';
import { InstanceRecommendationDTO } from 'src/app/app.module';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-instances',
  templateUrl: './instances.component.html',
  styleUrls: ['./instances.component.css']
})
export class InstancesComponent implements OnInit, OnDestroy {

  displayedColumns: string[] = [
    'instanceId',
    'instanceName',
    'finding',
    'currentInstanceType',
    'currentOnDemandPrice',
    'recommendedOnDemandPrice',
    'estimatedMonthlySavings',
    'currentState',
    'recommendedInstanceType',
    'region'
  ];

  dataSource!: MatTableDataSource<InstanceRecommendationDTO>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) {}

  ngOnInit(): void {
    // Subscribe to region changes
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('InstancesComponent - region updated:', region);
      this.loadInstanceRecommendations(); // fetch data for new region
    });

    // Fire initial region event to trigger load
    const currentRegion = this.awsService.getRegion();
    this.awsService.setCredentials({ ...this.awsService.getCredentials(), region: currentRegion });
  }

  ngOnDestroy(): void {
    if (this.regionSubscription) {
      this.regionSubscription.unsubscribe();
    }
  }

  loadInstanceRecommendations(): void {
    this.isLoading = true;
    this.awsService.getInstanceRecommendations().subscribe(
      data => {
        this.dataSource = new MatTableDataSource(data);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error => {
        console.error('Error fetching instance recommendations:', error);
        this.isLoading = false;
      }
    );
  }

  getFindingClass(finding: string): string {
    switch (finding?.toUpperCase()) {
      case 'UNDERPROVISIONED':
        return 'finding-underprovisioned';
      case 'OVERPROVISIONED':
        return 'finding-overprovisioned';
      case 'OPTIMIZED':
        return 'finding-optimized';
      default:
        return '';
    }
  }
}
