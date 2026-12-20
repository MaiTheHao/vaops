import { inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ProfileApiService } from '../api/profile.api.service';
import { UserProfile } from '../../shared/models/profile.model';

@Injectable({
  providedIn: 'root',
})
export class IdentityContextService {
  readonly userProfile = signal<UserProfile | null>(null);
  readonly lastSyncedAt = signal<Date | null>(null);

  private readonly profileApi = inject(ProfileApiService);

  async restoreSession(): Promise<void> {
    try {
      const profile = await firstValueFrom(this.profileApi.getMyProfile({ silent: true }));
      this.setProfile(profile);
    } catch {
      this.clearProfile();
    }
  }

  fetchProfile(): void {
    this.profileApi.getMyProfile().subscribe({
      next: (profile) => this.setProfile(profile),
      error: () => this.clearProfile(),
    });
  }

  clearProfile(): void {
    this.userProfile.set(null);
    this.lastSyncedAt.set(null);
  }

  private setProfile(profile: UserProfile): void {
    this.userProfile.set(profile);
    this.lastSyncedAt.set(new Date());
  }
}
