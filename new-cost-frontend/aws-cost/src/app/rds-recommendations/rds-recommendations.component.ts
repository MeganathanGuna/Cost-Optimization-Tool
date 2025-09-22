import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from 'src/app/services/aws.service';
import { RdsRecommendationDTO } from 'src/app/app.module';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-rds-recommendations',
  templateUrl: './rds-recommendations.component.html',
  styleUrls: ['./rds-recommendations.component.css']
})
export class RdsRecommendationsComponent implements OnInit, OnDestroy {
  displayedColumns: string[] = [
    'dbInstanceIdentifier',
    'dbClusterIdentifier',
    'engine',
    'utilization',
    'finding',
    'currentInstanceTypes',
    'currentStorageType',
    'currentPrice',
    'currentOndemandPrice',
    'recommendedInstanceTypes',
    'recommendedPrice',
    'recommendedOndemandPrice'
  ];
  dataSource!: MatTableDataSource<RdsRecommendationDTO>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) {}

  ngOnInit(): void {
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('RdsRecommendationsComponent - region updated:', region);
      this.loadRdsRecommendations();
    });

    // Trigger initial load for current region
    const currentRegion = this.awsService.getRegion();
    this.awsService.setCredentials({ ...this.awsService.getCredentials(), region: currentRegion });
  }

  ngOnDestroy(): void {
    if (this.regionSubscription) {
      this.regionSubscription.unsubscribe();
    }
  }

  loadRdsRecommendations(): void {
    this.isLoading = true;
    this.awsService.getRdsRecommendations().subscribe({
      next: (data: RdsRecommendationDTO[]) => {
        this.dataSource = new MatTableDataSource(data);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error: error => {
        console.error('Error fetching RDS recommendations:', error);
        this.isLoading = false;
      }
    });
  }
}
