import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Account, accountTypeLabel } from '../models/account.model';
import { AccountService } from '../services/account.service';
import { AuthService } from '../services/auth.service';
import { errorMessage } from '../services/error-message';

@Component({
  selector: 'app-accounts',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './accounts.component.html'
})
export class AccountsComponent implements OnInit {
  accounts?: Account[];
  errorMessage = '';
  customerId: number | null = null;
  readonly typeLabel = accountTypeLabel;

  constructor(private accountService: AccountService, private route: ActivatedRoute, public authService: AuthService) { }

  ngOnInit(): void {
    this.accountService.getAccounts().subscribe({
      next: accounts => this.accounts = accounts,
      error: err => this.errorMessage = errorMessage(err)
    });
    this.route.queryParamMap.subscribe(params => {
      const customer = params.get('customer');
      this.customerId = customer ? Number(customer) : null;
    });
  }

  get visibleAccounts(): Account[] {
    return (this.accounts ?? []).filter(a => this.customerId === null || a.customer.id === this.customerId);
  }
}
