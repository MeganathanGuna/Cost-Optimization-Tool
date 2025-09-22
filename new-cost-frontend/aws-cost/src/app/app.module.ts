import { NgModule } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { HttpClientModule } from '@angular/common/http';

import { AppRoutingModule } from './app-routing.module';

import { MatSidenavModule } from '@angular/material/sidenav';
import { MatListModule } from '@angular/material/list';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatSortModule } from '@angular/material/sort';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { MatSnackBarModule } from '@angular/material/snack-bar';

import { AppComponent } from './app.component';
import { BrowserAnimationsModule } from '@angular/platform-browser/animations';
import { DashboardComponent } from './components/dashboard/dashboard.component';
import { InstancesComponent } from './components/instances/instances.component';
import { VolumesComponent } from './components/volumes/volumes.component';
import { SnapshotsComponent } from './components/snapshots/snapshots.component';
import { ElasticIpsComponent } from './components/elastic-ips/elastic-ips.component';
import { BucketsComponent } from './components/buckets/buckets.component';
import { SecurityRemediateComponent } from './components/security-remediate/security-remediate.component';
import { LoginComponent } from './components/login/login.component';
import { SidebarComponent } from './components/sidebar/sidebar.component';
import { LayoutComponent } from './components/layout/layout.component';

import { AwsService } from './services/aws.service';
import { AuthGuard } from './guards/auth.guard';
import { NgChartsModule } from 'ng2-charts';
import { RdsRecommendationsComponent } from './rds-recommendations/rds-recommendations.component';
import { HelpDeskComponent } from './help-desk/help-desk.component';
import { RegisterComponent } from './register/register.component';
import { FirstloginComponent } from './firstlogin/firstlogin.component';

import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { LoginFormComponent } from './login-form/login-form.component';




@NgModule({
  declarations: [
    AppComponent,
    DashboardComponent,
    InstancesComponent,
    VolumesComponent,
    SnapshotsComponent,
    ElasticIpsComponent,
    BucketsComponent,
    SecurityRemediateComponent,
    LoginComponent,
    SidebarComponent,
    LayoutComponent,
    RdsRecommendationsComponent,
    HelpDeskComponent,
    RegisterComponent,
    FirstloginComponent,
    LoginFormComponent,
    
  ],
  imports: [
    BrowserModule,
    HttpClientModule,
    BrowserAnimationsModule,
    MatSidenavModule,
    MatListModule,
    MatIconModule,
    MatButtonModule,
    MatCardModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatProgressSpinnerModule,
    MatExpansionModule,
    MatTooltipModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    FormsModule,
    ReactiveFormsModule,
    MatSnackBarModule,
    AppRoutingModule,
    MatButtonToggleModule,
    NgChartsModule
  ],
  providers: [
    AwsService,
    AuthGuard
  ],
  bootstrap: [AppComponent]
})
export class AppModule { }
export interface InstanceRecommendationDTO {
  instanceId: string;
  instanceName: string;
  finding: string;
  recommendedInstanceState: string;
  recommendedInstanceType: string;
  region: string;
} 

export interface VolumeDTO {
  volumeId: string;
  size: string;
  state: string;
  attachmentState: string;
  volumeType: string;
  monthlyCostUSD?: string;          // Optional, new field
  potentialSavingsUSD?: string;     // Optional, new field
  reason?: string; 
}

export interface ElasticIpDTO {
  publicIp: string;
  associationId: string;
  unassociationId: string;
  potentialSavingsUSD?: string;
  reason?: string;
}

export interface S3BucketDTO {
  bucket_name: string;
  bucket_size: string;
  bucket_type: string;
  region: string;
  recommendation: string;
  estimated_savings?: string;
}

export interface RdsRecommendationDTO {
  dbInstanceIdentifier: string;
  dbClusterIdentifier: string;
  engine: string;
  utilization: string;
  finding: string;
  currentInstanceTypes: string[];
  currentStorageType: string;
  currentOndemandPrice: string;
  recommendedInstanceTypes: string[] | null;
  recommendedPrice: string;
  recommendedOndemandPrice: string;
}