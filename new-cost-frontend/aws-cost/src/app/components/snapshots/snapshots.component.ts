import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from '../../services/aws.service';
import { Subscription } from 'rxjs';

interface Snapshot {
  Name: string;
  SnapshotId: string;
  VolumeSizeGB: number;
  StorageUsedGB: number;
  StorageTier: string;
  Status: string;
  StartTime: Date;
}

@Component({
  selector: 'app-snapshots',
  templateUrl: './snapshots.component.html',
  styleUrls: ['./snapshots.component.css']
})
export class SnapshotsComponent implements OnInit, OnDestroy {

  displayedColumns: string[] = [
    'Name', 
    'SnapshotId', 
    'VolumeSizeGB', 
    'StorageUsedGB', 
    'StorageTier', 
    'Status', 
    'StartTime'
  ];

  dataSource!: MatTableDataSource<Snapshot>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) { }

  ngOnInit(): void {
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('SnapshotsComponent - region updated:', region);
      this.loadSnapshots();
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

  loadSnapshots(): void {
    this.isLoading = true;
    this.awsService.getSnapshots().subscribe({
      next: data => {
        this.dataSource = new MatTableDataSource(data);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error: error => {
        console.error('Error fetching snapshots:', error);
        this.isLoading = false;
      }
    });
  }
}
