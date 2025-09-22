import { ComponentFixture, TestBed } from '@angular/core/testing';

import { SecurityRemediateComponent } from './security-remediate.component';

describe('SecurityRemediateComponent', () => {
  let component: SecurityRemediateComponent;
  let fixture: ComponentFixture<SecurityRemediateComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      declarations: [ SecurityRemediateComponent ]
    })
    .compileComponents();

    fixture = TestBed.createComponent(SecurityRemediateComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
