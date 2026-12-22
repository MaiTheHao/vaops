import { map, Observable } from 'rxjs';
import { ConfirmDialogExtra, DialogStrategy } from './dialog.strategy';
import { CdkDialogWrapper } from '../core/cdk-dialog.wrapper';
import { GenericDialogComponent } from '../component/generic-dialog.component';

export class ConfirmStrategy implements DialogStrategy<boolean, ConfirmDialogExtra> {
  execute(
    wrapper: CdkDialogWrapper,
    title: string,
    message: string,
    extra?: ConfirmDialogExtra
  ): Observable<boolean> {
    return wrapper.open<boolean>(GenericDialogComponent, {
      width: '27.5rem',
      data: { title, message, type: 'confirm', ...extra }
    }).pipe(map(result => !!result));
  }
}
