import { Component } from '@angular/core';
import { Router } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar'; 
import { AwsService } from '../services/aws.service';

@Component({
  selector: 'app-register',
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.css']
})
export class RegisterComponent {
  name: string = '';
  email: string = '';
  createPassword: string = '';
  confirmPassword: string = '';
  constructor(
    private router: Router,
    private userService: AwsService,
    private snackBar: MatSnackBar 
  ) {}
  onSubmit() {
    if (this.createPassword !== this.confirmPassword) {
      this.snackBar.open('Passwords do not match!', 'Close', {
        duration: 3000,
        horizontalPosition: 'center',
        verticalPosition: 'top',
      });
      return;
    }
    if (
      this.name &&
      this.email &&
      this.createPassword
    ) {
      this.userService
        .registerUser(
          this.name,
          this.email,
          this.createPassword
        )
        .subscribe(
          (response) => {
            this.snackBar.open('Registration Successful!', 'Close', {
              duration: 3000,
              horizontalPosition: 'center',
              verticalPosition: 'top',
            });

            this.router.navigate(['/firstlogin']);
          },
          (error) => {
            this.snackBar.open('Registration Failed. Try again!', 'Close', {
              duration: 3000,
              horizontalPosition: 'center',
              verticalPosition: 'top',
            });
            console.error('Registration failed:', error);
          }
        );
    } else {
      this.snackBar.open('Please fill in all fields.', 'Close', {
        duration: 3000,
        horizontalPosition: 'center',
        verticalPosition: 'top',
      });
    }
  }

}
