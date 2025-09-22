import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RdsRecommendationsComponent } from './rds-recommendations.component';

describe('RdsRecommendationsComponent', () => {
  let component: RdsRecommendationsComponent;
  let fixture: ComponentFixture<RdsRecommendationsComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      declarations: [ RdsRecommendationsComponent ]
    })
    .compileComponents();

    fixture = TestBed.createComponent(RdsRecommendationsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
