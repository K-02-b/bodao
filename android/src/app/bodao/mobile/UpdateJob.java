package app.bodao.mobile;

import android.app.job.JobParameters;
import android.app.job.JobService;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateJob extends JobService {
  private AtomicBoolean cancelled;

  @Override
  public boolean onStartJob(JobParameters params) {
    AtomicBoolean stop = new AtomicBoolean(false);
    cancelled = stop;
    new Thread(
            () -> {
              boolean retry = false;
              try {
                Alerts.get(this).run(false, stop);
              } catch (Exception error) {
                retry = true;
              }
              if (!stop.get()) jobFinished(params, retry);
            },
            "Bodao-notices")
        .start();
    return true;
  }

  @Override
  public boolean onStopJob(JobParameters params) {
    if (cancelled != null) cancelled.set(true);
    return true;
  }
}
