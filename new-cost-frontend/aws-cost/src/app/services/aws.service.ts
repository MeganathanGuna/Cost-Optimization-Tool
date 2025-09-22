import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders  } from '@angular/common/http';
import { Observable, throwError, BehaviorSubject } from 'rxjs';
import { RdsRecommendationDTO,  } from 'src/app/app.module';
import { Router } from '@angular/router';
import { catchError, tap } from 'rxjs/operators';
import { map } from 'rxjs/operators';


interface AwsCredentials {
  accountName: string;
  accountId: string;
  region: string;
  roleArn: string;
}
interface AwsAccount {
  accountName: string;
}

interface CostData {
  estimatedGrandTotal: string;
  highestRegionSpend: string;
  highestRegionName: string;
  highestServiceSpend: string;
  highestServiceName: string;
}

interface OptimizationData {
  ec2Savings: number;
  ebsSavings: number;
  rdsSavings: number;
  eipSavings: number;
  s3Savings: number;
  underutilizedCount: number;
  optimizedCount: number;
  overprovisionedCount: number;
}

@Injectable({
  providedIn: 'root'
})
export class AwsService {

  private apiUrl = 'http://localhost:8080'; // Update with your Spring Boot URL
  private credentials: AwsCredentials | null = null;

  private regionSubject = new BehaviorSubject<string>(this.getRegion());
  region$ = this.regionSubject.asObservable();

  constructor(private http: HttpClient, private router: Router) {}

  registerUser(
    name: string,
    email: string,
    password: string
  ): Observable<any> {
    const body = { name, email, password };
    return this.http.post(`${this.apiUrl}/register`, body, {
      headers: new HttpHeaders({ 'Content-Type': 'application/json' }),
      responseType: 'json',
    });
  } 

  loginUser(email: string, password: string): Observable<any> {
    const body = { email, password };
    return this.http.post(`${this.apiUrl}/login`, body, {
      headers: new HttpHeaders({ 'Content-Type': 'application/json' }),
      responseType: 'json',
    });
  }


  getRegion(): string {
    if (this.credentials?.region) return this.credentials.region;

    const stored = sessionStorage.getItem('awsCredentials');
    if (stored) {
      const creds = JSON.parse(stored);
      return creds.region;
    }

    return '';
  }

  setCredentials(credentials: AwsCredentials): void {
  const previousRegion = this.credentials?.region;
  this.credentials = credentials;

  // Save to session storage
  sessionStorage.setItem('awsCredentials', JSON.stringify(credentials));

  // Notify region change if updated
  if (credentials.region !== previousRegion) {
    this.regionSubject.next(credentials.region);
  }
}


  getCredentials(): AwsCredentials {
  if (!this.credentials) {
    const stored = sessionStorage.getItem('awsCredentials');
    if (stored) {
      this.credentials = JSON.parse(stored);
    }
  }
  return this.credentials!;
}

  clearCredentials(): void {
    this.credentials = null;
    sessionStorage.removeItem('awsCredentials');
    this.router.navigate(['/login']);
  }

  private getAuthHeaders(): HttpHeaders {
    const creds = this.getCredentials();
    if (!creds) {
      this.clearCredentials();
      throw new Error('No AWS credentials available');
    }
    return new HttpHeaders({
      'X-AWS-AccountId': creds.accountId,
      'X-AWS-Region': creds.region
    });
  }

  // =========================
  // ✅ BACKEND API CALLS
  // =========================

  getOptimizationData(): Observable<OptimizationData> {
    return this.http.get<OptimizationData>(`${this.apiUrl}/optimization-data`, {
      headers: this.getAuthHeaders()
    });
  }

  getCostData(month: number, year: number): Observable<CostData> {
    return this.http.get<CostData>(`${this.apiUrl}/cost-data`, {
      headers: this.getAuthHeaders(),
      params: { month: month.toString(), year: year.toString() }
    }).pipe(
      catchError(err => {
        if (err.status === 401) this.clearCredentials();
        return throwError(err);
      })
    );
  }

  getInstanceRecommendations(): Observable<any> {
    return this.http.get(`${this.apiUrl}/instance`, {
      headers: this.getAuthHeaders()
    }).pipe(
      catchError(err => {
        if (err.status === 401) {
          this.clearCredentials();
        }
        return throwError(err);
      })
    );
  }

  getVolumes(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/volumes`, {
      headers: this.getAuthHeaders()
    });
  }

  getVolumeSavings(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/saveebs`, {
      headers: this.getAuthHeaders()
    });
  }

  getSnapshots(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/snapshots`, {
      headers: this.getAuthHeaders()
    });
  }

  getElasticIps(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/elastic-ips`, {
      headers: this.getAuthHeaders()
    });
  }

  getElasticIpSavings(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/elastic-ip-savings`, {
      headers: this.getAuthHeaders()
    });
  }

  getBuckets(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/buckets`, {
      headers: this.getAuthHeaders()
    });
  }

  getRdsRecommendations(): Observable<RdsRecommendationDTO[]> {
    return this.http.get<RdsRecommendationDTO[]>(`${this.apiUrl}/rds-recommendations`, {
      headers: this.getAuthHeaders()
    }).pipe(
      catchError(err => {
        if (err.status === 401) this.clearCredentials();
        return throwError(err);
      })
    );
  }

  getHelpDeskResponse(query: string): Observable<string> {
    return this.http.get(`${this.apiUrl}/help-desk`, {
      headers: this.getAuthHeaders(),
      responseType: 'text',
      params: { query }
    });
  }

  // ================
  // ✅ AWS Accounts
  // ================

  saveAwsCredentials(credentials: AwsCredentials): Observable<any> {
    const payload = {
      accountName: credentials.accountName,
      region: credentials.region,
      accountId: credentials.accountId,
      roleArn: credentials.roleArn
    };
    return this.http.post(`${this.apiUrl}/aws-credentials/save`, payload, {
      headers: new HttpHeaders({ 'Content-Type': 'application/json' }),
      responseType: 'json'
    });
  }

  getStoredAwsAccounts(): Observable<AwsAccount[]> {
    return this.http.get<AwsAccount[]>(`${this.apiUrl}/aws-credentials/accounts`);
  }

  getAwsCredentialsByAccount(accountName: string): Observable<AwsCredentials> {
    return this.http.get<any>(`${this.apiUrl}/aws-credentials/${accountName}`).pipe(
      map(response => ({
        accountName: response.accountName,
        accountId: response.accountId,
        region: response.region,
        roleArn: response.roleArn
      }))
    );
  }

  deleteAwsAccount(accountName: string): Observable<any> {
    return this.http.delete(`${this.apiUrl}/aws-credentials/${accountName}`);
  }

  validateCredentials(credentials: AwsCredentials): Observable<any> {
    return this.http.post(`${this.apiUrl}/validate`, {
      region: credentials.region,
      accountId: credentials.accountId,
      accountName: credentials.accountName,
      roleArn: credentials.roleArn
    }).pipe(
      catchError(err => {
        return throwError(err);
      })
    );
  }






}
