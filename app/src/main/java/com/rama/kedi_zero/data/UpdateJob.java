package com.rama.kedi_zero.data;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import com.rama.kedi_zero.helpers.Tasks;

/** Runs the update check once a day, even when the app is closed. */
public class UpdateJob extends JobService {
    private static final int JOB_ID = 4201;

    /** Safe to call on every start: does nothing when the job is already scheduled. */
    public static void schedule(Context context) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        for (JobInfo pending : scheduler.getAllPendingJobs()) {
            if (pending.getId() == JOB_ID) return;
        }
        JobInfo info = new JobInfo.Builder(JOB_ID, new ComponentName(context, UpdateJob.class))
                .setPeriodic(UpdateChecker.INTERVAL_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build();
        try {
            scheduler.schedule(info);
        } catch (RuntimeException ignored) {
            // The check on app start still covers a day with no job.
        }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context app = getApplicationContext();
        Tasks.io(() -> {
            int[] result = UpdateChecker.checkAll(app);
            // Ask the system to retry later when nothing could be reached at all.
            boolean retry = result[0] == 0 && result[1] > 0;
            jobFinished(params, retry);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
