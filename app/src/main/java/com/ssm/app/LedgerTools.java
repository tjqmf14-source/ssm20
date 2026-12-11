package com.ssm.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-selected documents are the only destination for exports. */
final class LedgerTools implements AutoCloseable {
    static final int EXPORT_BACKUP = 3101;
    static final int IMPORT_BACKUP = 3102;
    static final int EXPORT_CSV = 3103;
    private final Activity activity;
    private final LedgerUi ui;
    private final Runnable refresh;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private char[] password;
    private volatile boolean closed;
    private final PrivateDialogs dialogs;
    private final java.util.function.BooleanSupplier unlocked;
    private final java.util.ArrayDeque<Runnable> deferred = new java.util.ArrayDeque<>();
    private volatile boolean busy;

    LedgerTools(Activity activity, LedgerUi ui, Runnable refresh, PrivateDialogs dialogs,
                java.util.function.BooleanSupplier unlocked) {
        this.activity = activity;
        this.ui = ui;
        this.refresh = refresh;
        this.dialogs = dialogs;
        this.unlocked = unlocked;
    }

    void exportBackup() { requestPassword(false); }
    void importBackup() { requestPassword(true); }

    void exportCsv() {
        if (busy) { toast("파일 작업이 진행 중입니다"); return; }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "거지 키우기-거래내역.csv");
        launch(intent, EXPORT_CSV);
    }

    private void requestPassword(boolean restore) {
        if (busy) { toast("파일 작업이 진행 중입니다"); return; }
        LinearLayout fields = ui.column();
        fields.setPadding(ui.dp(22), ui.dp(6), ui.dp(22), ui.dp(12));
        EditText secret = passwordField("백업 비밀번호");
        fields.addView(secret);
        EditText confirmation = passwordField("비밀번호 확인");
        if (!restore) ui.add(fields, confirmation, 8);
        AlertDialog dialog = dialogs.builder()
                .setTitle(restore ? "백업 복원" : "암호화 백업")
                .setMessage(restore ? "파일을 만들 때 설정한 비밀번호를 입력해 주세요."
                        : "비밀번호는 10자 이상으로 정해 주세요. 비밀번호를 잃으면 백업을 복원할 수 없습니다.")
                .setView(fields).setPositiveButton("파일 선택", null).setNegativeButton("취소", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(-1).setOnClickListener(v -> {
            String value = secret.getText().toString();
            if ((!restore && value.length() < 10) || value.isEmpty()) {
                secret.setError("비밀번호를 확인해 주세요");
                return;
            }
            if (!restore && !value.equals(confirmation.getText().toString())) {
                confirmation.setError("비밀번호가 일치하지 않습니다");
                return;
            }
            clearPassword();
            password = value.toCharArray();
            secret.getText().clear();
            confirmation.getText().clear();
            dialog.dismiss();
            Intent intent = new Intent(restore ? Intent.ACTION_OPEN_DOCUMENT : Intent.ACTION_CREATE_DOCUMENT)
                    .setType(restore ? "*/*" : "application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE);
            if (!restore) intent.putExtra(Intent.EXTRA_TITLE, "거지 키우기-암호화백업.ssmbackup");
            launch(intent, restore ? IMPORT_BACKUP : EXPORT_BACKUP);
        }));
        dialog.show();
    }

    private EditText passwordField(String hint) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setSingleLine(true);
        field.setMinimumHeight(ui.dp(52));
        return field;
    }

    @SuppressWarnings("deprecation")
    private void launch(Intent intent, int request) {
        try {
            activity.startActivityForResult(intent, request);
        } catch (android.content.ActivityNotFoundException error) {
            clearPassword();
            toast("문서 선택 앱을 사용할 수 없습니다");
        }
    }

    boolean onActivityResult(int request, int result, Intent data) {
        if (request < EXPORT_BACKUP || request > EXPORT_CSV) return false;
        if (!unlocked.getAsBoolean()) {
            deferred.add(() -> onActivityResult(request, result, data));
            return true;
        }
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) {
            clearPassword();
            return true;
        }
        if (request != EXPORT_CSV && password == null) {
            toast("화면이 다시 생성되었습니다. 비밀번호를 입력해 다시 시도해 주세요.");
            return true;
        }
        if (busy) { clearPassword(); return true; }
        Uri document = data.getData();
        char[] filePassword = password;
        password = null;
        busy = true;
        toast("파일을 처리하고 있습니다");
        worker.execute(() -> {
            try {
                if (request == IMPORT_BACKUP) {
                    LedgerBackup.RestorePreview preview;
                    try (InputStream input = activity.getContentResolver().openInputStream(document)) {
                        if (input == null) throw new java.io.IOException("파일을 열지 못했습니다");
                        preview = LedgerBackup.inspect(activity, input, filePassword);
                    }
                    post(() -> showPreview(preview));
                } else {
                    try (OutputStream output = activity.getContentResolver().openOutputStream(document, "wt")) {
                        if (output == null) throw new java.io.IOException("파일에 쓸 수 없습니다");
                        if (request == EXPORT_CSV) LedgerBackup.exportCsv(activity, output);
                        else LedgerBackup.exportEncrypted(activity, output, filePassword);
                    }
                    post(() -> toast(request == EXPORT_CSV ? "CSV 내보내기를 완료했습니다" : "암호화 백업을 저장했습니다"));
                }
            } catch (Exception error) {
                busy = false;
                post(() -> toast("파일 처리 실패 · " + friendly(error)));
            } finally {
                if (filePassword != null) Arrays.fill(filePassword, '\0');
                if (request != IMPORT_BACKUP) busy = false;
            }
        });
        return true;
    }

    private void showPreview(LedgerBackup.RestorePreview preview) {
        busy = true;
        AlertDialog dialog = dialogs.builder().setTitle("복원 내용 확인")
                .setMessage("거래 " + preview.transactionCount + "건\n"
                        + "새 거래 " + preview.insertedTransactionCount + "건\n추가 항목 " + preview.insertCount + "개 · 동일 " + preview.duplicateCount
                        + "개 · 충돌 " + preview.conflictCount + "개\n\n"
                        + "충돌한 항목은 현재 기록을 유지합니다. 외부 연동은 복원 후 다시 연결해 주세요.")
                .setPositiveButton("복원", (d, w) -> {
                    busy = true;
                    worker.execute(() -> {
                        try {
                            LedgerBackup.RestoreResult result = LedgerBackup.restore(activity, preview);
                            post(() -> {
                                refresh.run();
                                toast("거래 " + result.insertedTransactionCount + "건을 복원했습니다");
                            });
                        } catch (Exception error) {
                            post(() -> toast("복원 실패 · " + friendly(error)));
                        } finally { busy = false; }
                    });
                }).setNegativeButton("취소", (d, w) -> busy = false).create();
        dialog.setOnCancelListener(d -> busy = false);
        dialog.show();
    }

    private void post(Runnable action) {
        activity.runOnUiThread(() -> {
            if (closed || activity.isFinishing() || activity.isDestroyed()) return;
            if (unlocked.getAsBoolean()) action.run();
            else deferred.add(action);
        });
    }

    private static String friendly(Exception error) {
        return error.getMessage() == null ? "파일과 비밀번호를 확인해 주세요" : error.getMessage();
    }

    private void toast(String message) { Toast.makeText(activity, message, Toast.LENGTH_LONG).show(); }
    private void clearPassword() {
        if (password != null) Arrays.fill(password, '\0');
        password = null;
    }

    void onUnlocked() {
        while (!deferred.isEmpty() && unlocked.getAsBoolean() && !closed) deferred.removeFirst().run();
    }

    @Override public void close() {
        closed = true;
        clearPassword();
        deferred.clear();
        worker.shutdown();
    }
}
