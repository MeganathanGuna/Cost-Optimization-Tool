import { Component } from '@angular/core';
import { Router } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar';
import { AwsService } from '../services/aws.service';

@Component({
  selector: 'app-firstlogin',
  templateUrl: './firstlogin.component.html',
  styleUrls: ['./firstlogin.component.css']
})
export class FirstloginComponent {
  email: string = '';
    password: string = '';
    showLoginForm: boolean = true; 
    constructor(
      private router: Router,
      private userService: AwsService,
      private snackBar: MatSnackBar
    ) {} 
    onSubmit(): void {
      if (!this.email || !this.password) {
        this.snackBar.open('Please enter both email and password!','Close',{
          duration: 3000,
          horizontalPosition: 'center',
          verticalPosition: 'top',
        });
        return; 
      } 
      this.userService.loginUser(this.email, this.password).subscribe(
        (response) => {
          console.log('Login successful:', response);
  
          if (response && response.name) {
            localStorage.setItem('userName', response.name); 
            console.log('Stored userName:', response.name);
          } else {
            console.warn('Login successful, but no email found in response.');
          }  
          this.snackBar.open('Login Successful!', 'Close', {
            duration: 3000,
            horizontalPosition: 'center',
            verticalPosition: 'top',
          });    
          this.router.navigate(['/login']); 
        },
        (error) => {
          console.error('Login failed:', error);
          this.snackBar.open(
            'Login Failed. Please check your credentials!',
            'Close',
            {
              duration: 3000,
              horizontalPosition: 'center',
              verticalPosition: 'top',
            }
          );
        }
      );
    }

}
