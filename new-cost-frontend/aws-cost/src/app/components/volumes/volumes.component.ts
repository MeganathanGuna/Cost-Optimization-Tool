import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from '../../services/aws.service';
import { VolumeDTO } from 'src/app/app.module';
import { Subscription, forkJoin } from 'rxjs';

@Component({
  selector: 'app-volumes',
  templateUrl: './volumes.component.html',
  styleUrls: ['./volumes.component.css']
})
export class VolumesComponent implements OnInit, OnDestroy {
  displayedColumns: string[] = [
    'volumeId', 
    'size', 
    'state', 
    'attachmentState', 
    'volumeType',
    'monthlyCostUSD',
    'potentialSavingsUSD',
    'reason'
  ];

  dataSource!: MatTableDataSource<VolumeDTO>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) { }

  ngOnInit(): void {
    // Subscribe to region changes
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('VolumesComponent - region updated:', region);
      this.loadVolumesWithSavings();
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

  loadVolumesWithSavings(): void {
    this.isLoading = true;

    // Use forkJoin to run both requests in parallel
    forkJoin({
      volumes: this.awsService.getVolumes(),
      savings: this.awsService.getVolumeSavings()
    }).subscribe({
      next: ({ volumes, savings }) => {
        volumes.forEach(volume => {
          const match = savings.find(s => s.VolumeId === volume.volumeId);
          if (match) {
            volume.monthlyCostUSD = match.MonthlyCostUSD;
            volume.potentialSavingsUSD = match.PotentialSavingsUSD;
            volume.reason = match.Reason;
          } else {
            volume.monthlyCostUSD = '-';
            volume.potentialSavingsUSD = '-';
            volume.reason = '-';
          }
        });

        this.dataSource = new MatTableDataSource(volumes);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error: (error) => {
        console.error('Error fetching volumes or savings data:', error);
        this.isLoading = false;
      }
    });
  }
}
