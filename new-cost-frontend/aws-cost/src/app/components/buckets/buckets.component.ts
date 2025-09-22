import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from '../../services/aws.service';
import { S3BucketDTO } from 'src/app/app.module';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-buckets',
  templateUrl: './buckets.component.html',
  styleUrls: ['./buckets.component.css']
})
export class BucketsComponent implements OnInit, OnDestroy {

  displayedColumns: string[] = [
    'bucket_name', 
    'bucket_size', 
    'bucket_type', 
    'region', 
    'recommendation', 
    'estimated_savings'
  ];
  
  dataSource!: MatTableDataSource<S3BucketDTO>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) {}

  ngOnInit(): void {
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('BucketsComponent - region updated:', region);
      this.loadBuckets();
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

  loadBuckets(): void {
    this.isLoading = true;
    this.awsService.getBuckets().subscribe({
      next: data => {
        this.dataSource = new MatTableDataSource(data);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error: error => {
        console.error('Error fetching buckets:', error);
        this.isLoading = false;
      }
    });
  }

}
