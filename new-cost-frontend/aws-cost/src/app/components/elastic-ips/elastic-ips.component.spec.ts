import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ElasticIpsComponent } from './elastic-ips.component';

describe('ElasticIpsComponent', () => {
  let component: ElasticIpsComponent;
  let fixture: ComponentFixture<ElasticIpsComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      declarations: [ ElasticIpsComponent ]
    })
    .compileComponents();

    fixture = TestBed.createComponent(ElasticIpsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
