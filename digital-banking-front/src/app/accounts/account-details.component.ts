import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Account, Operation, accountTypeLabel } from '../models/account.model';
import { AccountService } from '../services/account.service';
import { AuthService } from '../services/auth.service';
import { errorMessage } from '../services/error-message';

type Kind = 'credit' | 'debit' | 'transfer';

@Component({
  selector: 'app-account-details',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './account-details.component.html'
})
export class AccountDetailsComponent implements OnInit {
  account?: Account;
  operations: Operation[] = [];
  destinations: Account[] = [];
  loadError = '';
  operationError = '';
  done = '';
  sending = false;
  readonly typeLabel = accountTypeLabel;

  readonly form = this.fb.nonNullable.group({
    kind: this.fb.nonNullable.control<Kind>('credit'),
    destination: '',
    amount: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.01), Validators.pattern(/^\d+(\.\d{1,2})?$/)]),
    description: ''
  });

  private readonly id = this.route.snapshot.paramMap.get('id')!;

  constructor(
    private accountService: AccountService,
    private route: ActivatedRoute,
    private fb: FormBuilder,
    public authService: AuthService
  ) { }

  ngOnInit(): void {
    this.load();
    if (this.authService.isAdmin) {
      this.accountService.getAccounts().subscribe({
        next: accounts => this.destinations = accounts.filter(a => a.id !== this.id),
        error: err => this.operationError = errorMessage(err)
      });
    }
  }

  get isTransfer(): boolean {
    return this.form.controls.kind.value === 'transfer';
  }

  get canSubmit(): boolean {
    return this.form.valid && !this.sending && (!this.isTransfer || this.form.controls.destination.value !== '');
  }

  submit(): void {
    if (!this.canSubmit) {
      return;
    }
    const { kind, destination, description } = this.form.getRawValue();
    const amount = this.form.controls.amount.value!;
    this.sending = true; // blocks a double click from recording the operation twice
    this.operationError = '';
    this.done = '';

    const request = kind === 'transfer'
      ? this.accountService.transfer(this.id, destination, amount, description)
      : this.accountService.record(kind, this.id, amount, description);
    request.subscribe({
      next: () => {
        this.sending = false;
        this.done = 'Opération enregistrée.';
        this.form.reset({ kind, destination: '', amount: null, description: '' });
        this.load();
      },
      error: err => {
        this.sending = false;
        this.operationError = errorMessage(err);
      }
    });
  }

  private load(): void {
    forkJoin([this.accountService.getAccount(this.id), this.accountService.getOperations(this.id)]).subscribe({
      next: ([account, operations]) => {
        this.account = account;
        this.operations = operations.sort((a, b) => b.id - a.id);
      },
      error: err => this.loadError = errorMessage(err)
    });
  }
}
