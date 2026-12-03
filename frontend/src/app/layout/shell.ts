import { Component, DestroyRef, ElementRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { NotificationState } from '../core/notification';
import { CompanySettingsState } from '../core/settings';

const REFRESH_MS = 60_000;

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  host: { '(document:click)': 'onDocumentClick($event)' },
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly notifications = inject(NotificationState);
  private readonly settings = inject(CompanySettingsState);

  protected readonly menuOpen = signal(false);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  constructor() {
    inject(Router)
      .events.pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.menuOpen.set(false);
        setTimeout(() =>
          this.host
            .querySelector<HTMLElement>('nav a.active')
            ?.scrollIntoView({ inline: 'center', block: 'nearest' }),
        );
      });

    this.settings.refresh();
    this.notifications.refresh();
    const timer = setInterval(() => this.notifications.refresh(), REFRESH_MS);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }

  protected closeMenu(): void {
    this.menuOpen.set(false);
  }

  protected onDocumentClick(event: MouseEvent): void {
    if (this.menuOpen() && !(event.target as HTMLElement).closest('.menu')) {
      this.menuOpen.set(false);
    }
  }

  protected skipToContent(event: Event): void {
    event.preventDefault();
    this.host.querySelector<HTMLElement>('#conteudo')?.focus();
  }
}