import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Customer } from '../models/customer.model';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { errorMessage } from '../services/error-message';

const MONEY = [Validators.required, Validators.min(0), Validators.pattern(/^\d+(\.\d{1,2})?$/)];

@Component({
  selector: 'app-new-account',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './new-account.component.html'
})
export class NewAccountComponent implements OnInit {
  customers: Customer[] = [];
  errorMessage = '';
  sending = false;

  readonly form = this.fb.nonNullable.group({
    customer: [this.route.snapshot.queryParamMap.get('customer') ?? '', Validators.required],
    type: 'current',
    balance: [0, MONEY],
    overDraft: [0, MONEY],
    rate: [2.5, [Validators.required, Validators.min(0)]]
  });

  constructor(
    private accountService: AccountService,
    private customerService: CustomerService,
    private route: ActivatedRoute,
    private router: Router,
    private fb: FormBuilder
  ) { }

  ngOnInit(): void {
    this.customerService.getCustomers().subscribe({
      next: customers => this.customers = customers,
      error: err => this.errorMessage = errorMessage(err)
    });
  }

  get isSaving(): boolean {
    return this.form.controls.type.value === 'saving';
  }

  get canSubmit(): boolean {
    const { customer, balance, overDraft, rate } = this.form.controls;
    return !this.sending && customer.valid && balance.valid && (this.isSaving ? rate : overDraft).valid;
  }

  submit(): void {
    if (!this.canSubmit) {
      return;
    }
    const { customer, balance, overDraft, rate } = this.form.getRawValue();
    this.sending = true;
    this.errorMessage = '';
    const request = this.isSaving
      ? this.accountService.openSaving(Number(customer), balance, rate)
      : this.accountService.openCurrent(Number(customer), balance, overDraft);
    request.subscribe({
      next: account => this.router.navigate(['/admin/accounts', account.id]),
      error: err => {
        this.sending = false;
        this.errorMessage = errorMessage(err);
      }
    });
  }
}
