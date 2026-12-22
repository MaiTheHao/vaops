import { inject, Injectable, OnDestroy, signal } from '@angular/core';
import { Overlay, OverlayRef } from '@angular/cdk/overlay';
import { ComponentPortal } from '@angular/cdk/portal';
import { ToastContainerComponent } from './toast-container.component';

export type ToastSeverity = 'info' | 'warning' | 'error' | 'success';

export interface ToastOptions {
  severity?: ToastSeverity;
  durationMs?: number;
  title?: string;
}

export interface ToastItem {
  id: number;
  message: string;
  severity: ToastSeverity;
  durationMs: number;
  title?: string;
}

const DEFAULT_DURATION_MS = 4500;

@Injectable({ providedIn: 'root' })
export class ToastService implements OnDestroy {
  private readonly overlay = inject(Overlay);

  readonly toasts = signal<ToastItem[]>([]);

  private overlayRef: OverlayRef | null = null;
  private nextId = 0;
  private readonly timers = new Map<number, ReturnType<typeof setTimeout>>();

  show(message: string, options?: ToastOptions): void {
    const item: ToastItem = {
      id: this.nextId++,
      message,
      severity: options?.severity ?? 'info',
      durationMs: options?.durationMs ?? DEFAULT_DURATION_MS,
      title: options?.title,
    };
    this.toasts.update((items) => [...items, item]);
    this.ensureContainer();
    const timer = setTimeout(() => this.dismiss(item.id), item.durationMs);
    this.timers.set(item.id, timer);
  }

  dismiss(id: number): void {
    const timer = this.timers.get(id);
    if (timer !== undefined) {
      clearTimeout(timer);
      this.timers.delete(id);
    }
    this.toasts.update((items) => items.filter((toast) => toast.id !== id));
    if (this.toasts().length === 0) {
      this.disposeOverlay();
    }
  }

  ngOnDestroy(): void {
    this.timers.forEach((timer) => clearTimeout(timer));
    this.timers.clear();
    this.disposeOverlay();
  }

  private ensureContainer(): void {
    if (this.overlayRef) {
      return;
    }
    this.overlayRef = this.overlay.create({
      positionStrategy: this.overlay.position().global().end('16px').top('16px'),
      scrollStrategy: this.overlay.scrollStrategies.reposition(),
    });
    this.overlayRef.attach(new ComponentPortal(ToastContainerComponent));
  }

  private disposeOverlay(): void {
    this.overlayRef?.dispose();
    this.overlayRef = null;
  }
}
