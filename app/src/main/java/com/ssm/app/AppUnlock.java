package com.ssm.app;

import android.app.Activity;
import android.app.KeyguardManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

final class AppUnlock {
    private AppUnlock() {}

    static boolean available(Activity activity) {
        KeyguardManager keyguard = activity.getSystemService(KeyguardManager.class);
        return keyguard != null && keyguard.isDeviceSecure();
    }

    @SuppressWarnings("deprecation")
    static CancellationSignal request(Activity activity, Runnable success, Runnable cancelled) {
        CancellationSignal signal = new CancellationSignal();
        if (Build.VERSION.SDK_INT == 28) {
            CredentialFragment fragment = new CredentialFragment();
            fragment.success = success;
            fragment.cancelled = cancelled;
            activity.getFragmentManager().beginTransaction().add(fragment, "ssm-device-unlock").commit();
            signal.setOnCancelListener(() -> activity.runOnUiThread(fragment::finishCancelled));
            return signal;
        }
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                .setTitle("거지 키우기 잠금 해제")
                .setSubtitle("거래 내역을 보려면 인증해 주세요");
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else if (Build.VERSION.SDK_INT >= 29) {
            builder.setDeviceCredentialAllowed(true);
        } else {
            builder.setNegativeButton("취소", activity.getMainExecutor(), (d, w) -> cancelled.run());
        }
        builder.build().authenticate(signal, activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                success.run();
            }
            @Override public void onAuthenticationError(int code, CharSequence text) {
                cancelled.run();
            }
        });
        return signal;
    }
    @SuppressWarnings("deprecation")
    public static final class CredentialFragment extends android.app.Fragment {
        private Runnable success;
        private Runnable cancelled;
        private boolean started;
        private boolean finished;

        public CredentialFragment() {}

        @Override public void onCreate(android.os.Bundle saved) {
            super.onCreate(saved);
            setRetainInstance(true);
        }

        @Override public void onResume() {
            super.onResume();
            if (started) return;
            started = true;
            KeyguardManager keyguard = getActivity().getSystemService(KeyguardManager.class);
            android.content.Intent prompt = keyguard == null ? null
                    : keyguard.createConfirmDeviceCredentialIntent("거지 키우기 잠금 해제", "기기 암호로 인증해 주세요");
            if (prompt == null) finishCancelled();
            else startActivityForResult(prompt, 1);
        }

        @Override public void onActivityResult(int request, int result, android.content.Intent data) {
            if (request != 1 || finished) return;
            finished = true;
            Runnable action = result == Activity.RESULT_OK ? success : cancelled;
            if (action != null) action.run();
            remove();
        }

        void finishCancelled() {
            if (finished) return;
            finished = true;
            if (cancelled != null) cancelled.run();
            remove();
        }

        private void remove() {
            if (isAdded()) getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
        }
    }

}
