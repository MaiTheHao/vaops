import { Injectable, signal, computed } from '@angular/core';
import { AppConfig } from '../../shared/models/app-config.model';

@Injectable({
  providedIn: 'root',
})
export class AppConfigService {
  private readonly _config = signal<AppConfig | null>(null);

  public readonly config = computed(() => {
    const cfg = this._config();
    if (!cfg) {
      throw new Error('[AppConfigService] AppConfig has not been initialized');
    }
    return cfg;
  });

  public readonly apiUrl = computed(() => {
    const cfg = this.config();
    return cfg.apiUrl;
  });

  public async loadConfig(): Promise<void> {
    const timestamp = Date.now();
    const [defaultResult, overrideResult] = await Promise.allSettled([
      fetch(`/config.default.json?v=${timestamp}`),
      fetch(`/config.override.json?v=${timestamp}`),
    ]);

    if (defaultResult.status === 'rejected' || !defaultResult.value.ok) {
      const reason =
        defaultResult.status === 'rejected'
          ? defaultResult.reason
          : `Status: ${defaultResult.value.status}`;
      throw new Error(`[AppConfigService] Failed to load config.default.json (${String(reason)})`);
    }

    const defaultConfig = this.validatePartialConfig(
      await this.parseJson(defaultResult.value, 'config.default.json'),
      'config.default.json',
    );

    let overrideConfig: Partial<AppConfig> = {};
    if (overrideResult.status === 'rejected') {
      throw new Error(
        `[AppConfigService] Failed to load config.override.json (${String(overrideResult.reason)})`,
      );
    }
    if (overrideResult.value.status !== 404) {
      if (!overrideResult.value.ok) {
        throw new Error(
          `[AppConfigService] Failed to load config.override.json (Status: ${overrideResult.value.status})`,
        );
      }
      overrideConfig = this.validatePartialConfig(
        await this.parseJson(overrideResult.value, 'config.override.json'),
        'config.override.json',
      );
    }

    const apiUrl = overrideConfig.apiUrl || defaultConfig.apiUrl;
    if (!apiUrl) {
      throw new Error(
        '[AppConfigService] Missing required configuration: "apiUrl" must be provided in config files',
      );
    }

    const mergedConfig: AppConfig = {
      apiUrl,
      appTitle: overrideConfig.appTitle || defaultConfig.appTitle,
      featureFlags: {
        ...(defaultConfig.featureFlags || {}),
        ...(overrideConfig.featureFlags || {}),
      },
    };

    this._config.set(mergedConfig);
  }

  private async parseJson(response: Response, fileName: string): Promise<unknown> {
    try {
      return await response.json();
    } catch (error) {
      throw new Error(`[AppConfigService] Failed to parse ${fileName}`, { cause: error });
    }
  }

  private validatePartialConfig(raw: unknown, fileName: string): Partial<AppConfig> {
    if (typeof raw !== 'object' || raw === null || Array.isArray(raw)) {
      throw new Error(`[AppConfigService] Invalid ${fileName}: expected a JSON object`);
    }

    const value = raw as Record<string, unknown>;
    const config: {
      apiUrl?: string;
      appTitle?: string;
      featureFlags?: Record<string, boolean>;
    } = {};

    if ('apiUrl' in value) {
      const apiUrl = value['apiUrl'];
      if (typeof apiUrl !== 'string' || apiUrl.trim() === '') {
        throw new Error(
          `[AppConfigService] Invalid ${fileName}: "apiUrl" must be a non-empty string`,
        );
      }
      config.apiUrl = apiUrl;
    }

    if ('appTitle' in value) {
      const appTitle = value['appTitle'];
      if (typeof appTitle !== 'string') {
        throw new Error(`[AppConfigService] Invalid ${fileName}: "appTitle" must be a string`);
      }
      config.appTitle = appTitle;
    }

    if ('featureFlags' in value) {
      const flags = value['featureFlags'];
      if (typeof flags !== 'object' || flags === null || Array.isArray(flags)) {
        throw new Error(
          `[AppConfigService] Invalid ${fileName}: "featureFlags" must be a JSON object`,
        );
      }
      const entries = Object.entries(flags);
      for (const [key, flag] of entries) {
        if (typeof flag !== 'boolean') {
          throw new Error(
            `[AppConfigService] Invalid ${fileName}: "featureFlags.${key}" must be a boolean`,
          );
        }
      }
      config.featureFlags = Object.fromEntries(entries);
    }

    return config;
  }
}
