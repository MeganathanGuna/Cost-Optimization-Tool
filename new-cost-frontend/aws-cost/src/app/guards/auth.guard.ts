import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, CanActivate, RouterStateSnapshot, UrlTree } from '@angular/router';
import { Observable } from 'rxjs';
import { AwsService } from 'src/app/services/aws.service';

@Injectable({
  providedIn: 'root'
})
export class AuthGuard implements CanActivate {


  constructor(private awsService: AwsService, private router: Router) {}

  canActivate(
    next: ActivatedRouteSnapshot,
    state: RouterStateSnapshot): boolean {
    
    const credentials = this.awsService.getCredentials();
    
    if (credentials) {
      return true;
    }
    
    // Redirect to login page with return URL
    this.router.navigate(['/firstlogin'], { queryParams: { returnUrl: state.url } });
    return false;
  }
  
}
