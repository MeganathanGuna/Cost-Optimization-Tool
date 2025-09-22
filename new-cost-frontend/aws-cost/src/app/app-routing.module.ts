import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { DashboardComponent } from './components/dashboard/dashboard.component';
import { InstancesComponent } from './components/instances/instances.component';
import { VolumesComponent } from './components/volumes/volumes.component';
import { SnapshotsComponent } from './components/snapshots/snapshots.component';
import { ElasticIpsComponent } from './components/elastic-ips/elastic-ips.component';
import { BucketsComponent } from './components/buckets/buckets.component';
import { SecurityRemediateComponent } from './components/security-remediate/security-remediate.component';
import { LoginComponent } from './components/login/login.component';
import { AuthGuard } from './guards/auth.guard';
import { LayoutComponent } from './components/layout/layout.component';
import { RdsRecommendationsComponent } from './rds-recommendations/rds-recommendations.component';
import { RegisterComponent } from './register/register.component';
import { FirstloginComponent } from './firstlogin/firstlogin.component';

const routes: Routes = [
  { path: 'firstlogin', component: FirstloginComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'login', component: LoginComponent },
  { 
    path: '', 
    component: LayoutComponent,
    canActivate: [AuthGuard],
    children: [
      
      { path: 'dashboard', component: DashboardComponent },
      { path: 'instances', component: InstancesComponent },
      { path: 'volumes', component: VolumesComponent },
      { path: 'snapshots', component: SnapshotsComponent },
      { path: 'elastic-ips', component: ElasticIpsComponent },
      { path: 'buckets', component: BucketsComponent },
      { path: 'rds-recommendations', component: RdsRecommendationsComponent },
      { path: 'security-remediate', component: SecurityRemediateComponent },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' }
    ]
  },
  { path: '**', redirectTo: 'firstlogin' }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule { }