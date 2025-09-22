import { Component, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { MatTableDataSource } from '@angular/material/table';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { AwsService } from '../../services/aws.service';
import { ElasticIpDTO } from 'src/app/app.module';
import { Subscription, forkJoin } from 'rxjs';

@Component({
  selector: 'app-elastic-ips',
  templateUrl: './elastic-ips.component.html',
  styleUrls: ['./elastic-ips.component.css']
})
export class ElasticIpsComponent implements OnInit, OnDestroy {

  displayedColumns: string[] = [
    'publicIp', 
    'associationId', 
    'unassociationId', 
    'potentialSavingsUSD',  
    'reason'
  ];
  dataSource!: MatTableDataSource<ElasticIpDTO>;
  isLoading = true;
  regionSubscription!: Subscription;

  @ViewChild(MatPaginator) paginator!: MatPaginator;
  @ViewChild(MatSort) sort!: MatSort;

  constructor(private awsService: AwsService) {}

  ngOnInit(): void {
    this.regionSubscription = this.awsService.region$.subscribe(region => {
      console.log('ElasticIpsComponent - region updated:', region);
      this.loadElasticIpsWithSavings();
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

  loadElasticIpsWithSavings(): void {
    this.isLoading = true;
    forkJoin({
      elasticIps: this.awsService.getElasticIps(),
      savings: this.awsService.getElasticIpSavings()
    }).subscribe({
      next: ({ elasticIps, savings }) => {
        const mergedData = elasticIps.map(ip => {
          const matching = savings.find(s => s.PublicIp === ip.publicIp);
          return {
            ...ip,
            potentialSavingsUSD: matching?.PotentialSavingsUSD || '-',
            reason: matching?.Reason || '-'
          };
        });
        this.dataSource = new MatTableDataSource(mergedData);
        this.dataSource.paginator = this.paginator;
        this.dataSource.sort = this.sort;
        this.isLoading = false;
      },
      error: (error) => {
        console.error('Error fetching Elastic IPs or savings:', error);
        this.isLoading = false;
      }
    });
  }

}
