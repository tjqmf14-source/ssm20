package com.ssm.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class LedgerBackup {
    private static final byte[] MAGIC = {'S', 'S', 'M', 'B', '\r', '\n', 0, 1};
    private static final int ITERATIONS = 310_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private static final int HEADER_BYTES = MAGIC.length + Integer.BYTES + SALT_BYTES + IV_BYTES;
    private static final int MAX_PAYLOAD_BYTES = 16 * 1024 * 1024;
    private static final int MAX_ROWS = 100_000;
    private static final int MAX_TEXT_BYTES = 128 * 1024;
    private static final int GAME_MAGIC = 0x47414D45; // 'GAME' 선택 확장 블록 (하위 호환)
    private static final int META_MAGIC = 0x4D455441; // 'META' 도감·파트너·캠핑배치·반복고정지출 확장 블록 (하위 호환)
    private static final String INVALID_FILE = "지원하지 않거나 손상된 거지 키우기 백업 파일입니다.";
    private static final String LIMIT_EXCEEDED = "백업 파일의 크기 또는 항목 수가 지원 한도를 초과했습니다.";
    private static final String REMOTE_FILTER = "remote_id IS NOT NULL AND trim(remote_id) <> '' "
            + "AND transaction_id IN (SELECT transaction_id FROM transactions)";

    // Version 1 writes a row count for each table below in this order, then its typed column values.
    // SQLite row IDs and synchronization work are local to the installation.
    private static final Table TRANSACTIONS = new Table("transactions", 1,
            "transaction_id source_key source_package merchant amount type category payment_method "
                    + "occurred_at raw_text manual status kind excluded deleted_at original_transaction_id "
                    + "review_reason created_at updated_at revision",
            "amount occurred_at manual excluded deleted_at created_at updated_at revision");
    private static final Table RULES = new Table("merchant_rules", 1,
            "merchant_key category updated_at", "updated_at");
    private static final Table EVENTS = new Table("notification_events", 1,
            "event_id transaction_id owner_transaction_id source_package source_key received_at occurred_at "
                    + "raw_text parser_version",
            "received_at occurred_at parser_version");
    private static final Table HISTORY = new Table("edit_history", 4,
            "transaction_id changed_at action previous_snapshot", "changed_at");
    private static final Table REMOTE = new Table("sync_targets", 2,
            "transaction_id target remote_id updated_at", "updated_at");
    private static final Table BUDGET = new Table(LedgerPreferences.BUDGET_TABLE, 1, "period amount", "amount");
    private static final Table CATEGORIES = new Table(LedgerPreferences.CATEGORY_TABLE, 1, "name", "");
    private static final List<Table> TABLES = List.of(TRANSACTIONS, RULES, EVENTS, HISTORY, REMOTE,
            BUDGET, CATEGORIES);
    private static final Set<String> KINDS = Set.of("expense", "income", "refund", "transfer", "reward");
    private static final Set<String> STATUSES = Set.of("confirmed", "review");
    private static final Set<String> TARGETS = Set.of("calendar_google", "calendar_samsung", "notion");
    private static final Set<String> POSITIVE_NUMBERS = Set.of("amount", "revision");
    private static final Set<String> BINARY_NUMBERS = Set.of("manual", "excluded");

    private LedgerBackup() {}

    /** Writes the backup to the caller's stream. The caller retains the stream and password. */
    public static void exportEncrypted(Context context, OutputStream destination, char[] password)
            throws IOException {
        if (password == null || password.length < 8 || password.length > 1024) {
            throw new IOException("백업 암호는 8자 이상, 1,024자 이하로 입력해 주세요.");
        }
        BoundedBuffer snapshot = new BoundedBuffer(MAX_PAYLOAD_BYTES);
        try {
            writeSnapshot(context, snapshot);
            try {
                parse(snapshot.buffer(), snapshot.size());
            } catch (IOException e) {
                throw new IOException("백업에 넣을 가계부 데이터가 유효하지 않습니다.");
            }
            byte[] header = new byte[HEADER_BYTES];
            new SecureRandom().nextBytes(header);
            ByteBuffer.wrap(header).put(MAGIC).putInt(ITERATIONS);
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, header, password)
                    .doFinal(snapshot.buffer(), 0, snapshot.size());
            destination.write(header);
            destination.write(encrypted);
            destination.flush();
        } catch (GeneralSecurityException e) {
            throw new IOException("백업을 암호화하지 못했습니다.");
        } catch (SQLiteException e) {
            throw new IOException("가계부 데이터를 읽지 못했습니다.");
        } finally {
            snapshot.erase();
        }
    }

    /** Verifies authentication and validates the complete file before examining the live ledger. */
    public static RestorePreview inspect(Context context, InputStream source, char[] password)
            throws IOException {
        if (password == null || password.length == 0 || password.length > 1024) {
            throw new IOException("백업 암호를 입력해 주세요.");
        }
        byte[] header = new byte[HEADER_BYTES];
        DataInputStream input = new DataInputStream(source);
        try {
            input.readFully(header);
        } catch (java.io.EOFException e) {
            throw invalidFile();
        }
        if (!Arrays.equals(MAGIC, Arrays.copyOf(header, MAGIC.length))
                || ByteBuffer.wrap(header).getInt(MAGIC.length) != ITERATIONS) {
            throw invalidFile();
        }
        BoundedBuffer ciphertext = new BoundedBuffer(MAX_PAYLOAD_BYTES + TAG_BYTES);
        byte[] buffer = new byte[8192];
        for (int size; (size = input.read(buffer)) != -1;) ciphertext.write(buffer, 0, size);
        if (ciphertext.size() < TAG_BYTES) throw invalidFile();

        byte[] plaintext;
        try {
            plaintext = cipher(Cipher.DECRYPT_MODE, header, password)
                    .doFinal(ciphertext.buffer(), 0, ciphertext.size());
        } catch (GeneralSecurityException e) {
            throw new IOException("백업 암호가 맞지 않거나 파일이 손상되었습니다.");
        }
        Snapshot snapshot;
        try {
            snapshot = parse(plaintext, plaintext.length);
        } catch (java.io.EOFException e) {
            throw invalidFile();
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
        return new RestorePreview(snapshot, merge(context, snapshot, false));
    }

    /** Rechecks conflicts against the current ledger and commits all eligible rows in one write. */
    public static RestoreResult restore(Context context, RestorePreview preview) throws IOException {
        RestoreResult result = merge(context, preview.snapshot, true);
        SsmWidgetHelper.updateAll(context);
        return result;
    }

    /** Writes active ledger transactions as UTF-8 CSV. The caller owns the destination stream. */
    public static int exportCsv(Context context, OutputStream destination) throws IOException {
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(destination, StandardCharsets.UTF_8));
        writer.write("\uFEFF거래 ID,일시 (UTC),가맹점,금액 (KRW),거래 유형,분류,결제수단,상태,통계 제외\r\n");
        int count = 0;
        String[] columns = {"transaction_id", "occurred_at", "merchant", "amount", "kind",
                "category", "payment_method", "status", "excluded"};
        try (TransactionDb helper = new TransactionDb(context);
             Cursor cursor = helper.getReadableDatabase().query("transactions", columns,
                     "deleted_at=0", null, null, null, "occurred_at ASC, transaction_id ASC")) {
            while (cursor.moveToNext()) {
                String[] fields = {
                        csvText(cursor.getString(0)),
                        csvText(Instant.ofEpochMilli(cursor.getLong(1)).toString()),
                        csvText(cursor.getString(2)),
                        Long.toString(cursor.getLong(3)),
                        csvText(cursor.getString(4)),
                        csvText(cursor.getString(5)),
                        csvText(cursor.getString(6)),
                        csvText(cursor.getString(7)),
                        cursor.getLong(8) == 0 ? "0" : "1"
                };
                writer.write(String.join(",", fields));
                writer.write("\r\n");
                count++;
            }
        } catch (SQLiteException e) {
            throw new IOException("가계부 데이터를 읽지 못했습니다.");
        }
        writer.flush();
        return count;
    }

    private static String csvText(String value) {
        int first = 0;
        while (first < value.length()
                && (Character.isWhitespace(value.charAt(first)) || Character.isSpaceChar(value.charAt(first)))) {
            first++;
        }
        boolean formula = !value.isEmpty() && ("\t\r\n".indexOf(value.charAt(0)) >= 0
                || (first < value.length() && "=+-@＝＋－＠".indexOf(value.charAt(first)) >= 0));
        return "\"" + (formula ? "'" : "") + value.replace("\"", "\"\"") + "\"";
    }

    private static Cipher cipher(int mode, byte[] header, char[] password) throws GeneralSecurityException {
        int saltOffset = MAGIC.length + Integer.BYTES;
        int ivOffset = saltOffset + SALT_BYTES;
        byte[] salt = Arrays.copyOfRange(header, saltOffset, ivOffset);
        byte[] iv = Arrays.copyOfRange(header, ivOffset, HEADER_BYTES);
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(8 * TAG_BYTES, iv));
            cipher.updateAAD(header);
            return cipher;
        } finally {
            spec.clearPassword();
            if (key != null) Arrays.fill(key, (byte) 0);
        }
    }

    private static void writeSnapshot(Context context, BoundedBuffer buffer) throws IOException {
        try (TransactionDb helper = new TransactionDb(context)) {
            SQLiteDatabase db = helper.getReadableDatabase();
            db.beginTransactionNonExclusive();
            try {
                DataOutputStream data = new DataOutputStream(buffer);
                int remaining = MAX_ROWS;
                for (Table table : TABLES) {
                    String filter = table == REMOTE ? REMOTE_FILTER : null;
                    try (Cursor cursor = db.query(table.name, table.columns, filter,
                            null, null, null, table.order)) {
                        int count = cursor.getCount();
                        if (count > remaining) throw new IOException(LIMIT_EXCEEDED);
                        remaining -= count;
                        data.writeInt(count);
                        while (cursor.moveToNext()) {
                            Row row = table.readCursor(cursor);
                            validate(row);
                            for (int i = 0; i < table.columns.length; i++) {
                                if (table.integers[i]) {
                                    data.writeLong((Long) row.values[i]);
                                } else {
                                    writeText(data, (String) row.values[i]);
                                }
                            }
                        }
                    }
                }
                writeGameExtension(db, data);
                writeMetaExtension(context, data);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    private static void writeGameExtension(SQLiteDatabase db, DataOutputStream data) throws IOException {
        SsmGameEngine.ensureSchema(db);
        data.writeInt(GAME_MAGIC);
        try (Cursor c = db.rawQuery(
                "SELECT total_xp, coin_balance, selected_world FROM player_profile WHERE player_id=?",
                new String[]{SsmGameEngine.PLAYER_ID})) {
            if (c.moveToFirst()) {
                data.writeInt(1);
                data.writeInt(c.getInt(0));
                data.writeInt(c.getInt(1));
                writeText(data, c.getString(2));
            } else {
                data.writeInt(0);
            }
        }
        try (Cursor c = db.rawQuery("SELECT item_id, acquired_at, source FROM game_inventory ORDER BY acquired_at ASC", null)) {
            data.writeInt(c.getCount());
            while (c.moveToNext()) {
                writeText(data, c.getString(0));
                data.writeLong(c.getLong(1));
                writeText(data, c.getString(2));
            }
        }
        try (Cursor c = db.rawQuery("SELECT slot, item_id, equipped_at FROM game_equipped", null)) {
            data.writeInt(c.getCount());
            while (c.moveToNext()) {
                writeText(data, c.getString(0));
                writeText(data, c.getString(1));
                data.writeLong(c.getLong(2));
            }
        }
        try (Cursor c = db.rawQuery(
                "SELECT reward_event_id, reward_type, xp_amount, coin_amount, reward_period, status, created_at FROM reward_ledger", null)) {
            data.writeInt(c.getCount());
            while (c.moveToNext()) {
                writeText(data, c.getString(0));
                writeText(data, c.getString(1));
                data.writeInt(c.getInt(2));
                data.writeInt(c.getInt(3));
                writeText(data, c.getString(4));
                writeText(data, c.getString(5));
                data.writeLong(c.getLong(6));
            }
        }
    }

    private static void writeMetaExtension(Context context, DataOutputStream data) throws IOException {
        data.writeInt(META_MAGIC);
        writeText(data, WorldAdventureEngine.exportMetaJson(context));
    }

    private static void writeText(DataOutputStream data, String value) throws IOException {
        if (value == null) {
            data.writeInt(-1);
            return;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        try {
            if (bytes.length > MAX_TEXT_BYTES) throw new IOException(LIMIT_EXCEEDED);
            data.writeInt(bytes.length);
            data.write(bytes);
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }

    private static Snapshot parse(byte[] payload, int size) throws IOException {
        Snapshot snapshot = new Snapshot();
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(payload, 0, size));
        int remaining = MAX_ROWS;
        for (Table table : TABLES) {
            int count = data.readInt();
            if (count < 0 || count > remaining) throw invalidFile();
            remaining -= count;
            List<Row> rows = new ArrayList<>();
            Set<List<Object>> keys = new HashSet<>();
            for (int rowIndex = 0; rowIndex < count; rowIndex++) {
                Object[] values = new Object[table.columns.length];
                for (int i = 0; i < values.length; i++) {
                    if (table.integers[i]) {
                        values[i] = data.readLong();
                    } else {
                        values[i] = readText(data);
                    }
                }
                Row row = new Row(table, values);
                validate(row);
                if (table != HISTORY && !keys.add(row.key())) throw invalidFile();
                rows.add(row);
            }
            snapshot.rows.put(table, rows);
        }
        if (data.available() > 0) {
            int magic = data.readInt();
            if (magic != GAME_MAGIC) throw invalidFile();
            readGameExtension(data, snapshot);
        }
        if (data.available() > 0) {
            int metaMagic = data.readInt();
            if (metaMagic != META_MAGIC) throw invalidFile();
            snapshot.metaJson = readText(data);
        }
        if (data.read() != -1) throw invalidFile();
        snapshot.validateRelationships();
        snapshot.calculateTotals();
        return snapshot;
    }

    private static void readGameExtension(DataInputStream data, Snapshot snapshot) throws IOException {
        int hasProfile = data.readInt();
        if (hasProfile == 1) {
            snapshot.hasGameProfile = true;
            snapshot.gameTotalXp = Math.max(0, data.readInt());
            snapshot.gameCoins = Math.max(0, data.readInt());
            String world = readText(data);
            snapshot.gameWorld = (world == null || world.isBlank()) ? SsmGameEngine.WORLDS.get(0).id() : world;
        } else if (hasProfile != 0) {
            throw invalidFile();
        }
        int invCount = data.readInt();
        if (invCount < 0 || invCount > 500) throw invalidFile();
        for (int i = 0; i < invCount; i++) {
            String itemId = readText(data);
            long acquiredAt = data.readLong();
            String source = readText(data);
            if (itemId != null && !itemId.isBlank()) {
                snapshot.gameInventory.add(new Object[]{itemId, acquiredAt, source == null ? "backup" : source});
            }
        }
        int eqCount = data.readInt();
        if (eqCount < 0 || eqCount > 32) throw invalidFile();
        for (int i = 0; i < eqCount; i++) {
            String slot = readText(data);
            String itemId = readText(data);
            long equippedAt = data.readLong();
            if (slot != null && !slot.isBlank() && itemId != null && !itemId.isBlank()) {
                snapshot.gameEquipped.add(new Object[]{slot, itemId, equippedAt});
            }
        }
        int rewCount = data.readInt();
        if (rewCount < 0 || rewCount > 50_000) throw invalidFile();
        for (int i = 0; i < rewCount; i++) {
            String eventId = readText(data);
            String rType = readText(data);
            int xp = Math.max(0, data.readInt());
            int coins = Math.max(0, data.readInt());
            String period = readText(data);
            String st = readText(data);
            long createdAt = data.readLong();
            if (eventId != null && !eventId.isBlank()) {
                snapshot.gameRewards.add(new Object[]{eventId, rType == null ? "" : rType, xp, coins,
                        period == null ? "" : period, st == null ? "granted" : st, createdAt});
            }
        }
    }

    private static String readText(DataInputStream data) throws IOException {
        int size = data.readInt();
        if (size == -1) return null;
        if (size < 0 || size > MAX_TEXT_BYTES || size > data.available()) throw invalidFile();
        byte[] text = new byte[size];
        try {
            data.readFully(text);
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(text)).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            throw invalidFile();
        } finally {
            Arrays.fill(text, (byte) 0);
        }
    }

    private static void validate(Row row) throws IOException {
        for (int i = 0; i < row.table.columns.length; i++) {
            String column = row.table.columns[i];
            if (row.table.integers[i]) {
                long number = (long) row.values[i];
                if ((number < 0 && !"occurred_at".equals(column))
                        || (POSITIVE_NUMBERS.contains(column) && number == 0)
                        || (BINARY_NUMBERS.contains(column) && number > 1)
                        || ("revision".equals(column) && number == Long.MAX_VALUE)
                        || ("parser_version".equals(column) && number > Integer.MAX_VALUE)) {
                    throw invalidFile();
                }
                continue;
            }
            String value = (String) row.values[i];
            if ("original_transaction_id".equals(column) && value == null) continue;
            if (value == null || value.indexOf('\0') >= 0) throw invalidFile();
            switch (column) {
                case "transaction_id":
                case "original_transaction_id":
                case "owner_transaction_id":
                case "event_id":
                case "remote_id":
                    if (value.trim().isEmpty() || value.length() > 512
                            || value.chars().anyMatch(Character::isISOControl)) throw invalidFile();
                    break;
                case "merchant_key":
                case "merchant":
                case "action":
                    if (value.trim().isEmpty()) throw invalidFile();
                    break;
                case "type":
                case "kind":
                    if (!KINDS.contains(value)) throw invalidFile();
                    break;
                case "status":
                    if (!STATUSES.contains(value)) throw invalidFile();
                    break;
                case "target":
                    if (!TARGETS.contains(value)) throw invalidFile();
                    break;
                case "period":
                    if (!LedgerPreferences.validPeriod(value)) throw invalidFile();
                    break;
                case "name":
                    if (!LedgerPreferences.validCategory(value)) throw invalidFile();
                    break;
                default:
                    break;
            }
        }
    }

    private static RestoreResult merge(Context context, Snapshot snapshot, boolean commit) throws IOException {
        MergeCounts counts = new MergeCounts();
        Set<String> conflicts = new HashSet<>();
        Map<List<Object>, Integer> historyOccurrences = new HashMap<>();
        Map<String, Long> refundedAmounts = new HashMap<>();
        try (TransactionDb helper = new TransactionDb(context)) {
            SQLiteDatabase db = helper.getWritableDatabase();
            db.beginTransactionNonExclusive();
            try {
                for (Table table : TABLES) {
                    for (Row row : snapshot.rows.get(table)) {
                        String parent = row.parent();
                        if ((parent != null && conflicts.contains(parent))
                                || (table == EVENTS && conflicts.contains(row.text("owner_transaction_id")))
                                || (table == REMOTE && hasPendingRemoteDeletion(db, row))) {
                            if (table == TRANSACTIONS) conflicts.add((String) row.values[0]);
                            counts.conflicts++;
                            continue;
                        }
                        try (Cursor cursor = db.query(table.name, table.columns, table.where,
                                row.keyArguments(), null, null, null)) {
                            if (table == HISTORY) {
                                int earlier = historyOccurrences.getOrDefault(row.key(), 0);
                                historyOccurrences.put(row.key(), earlier + 1);
                                if (cursor.getCount() > earlier) {
                                    counts.duplicates++;
                                    continue;
                                }
                            } else if (cursor.moveToFirst()) {
                                if (row.matches(table.readCursor(cursor))) {
                                    counts.duplicates++;
                                } else {
                                    if (table == TRANSACTIONS) conflicts.add((String) row.values[0]);
                                    counts.conflicts++;
                                }
                                continue;
                            }
                        }
                        if (row.isConfirmedRefund() && parent != null
                                && !reserveRefund(db, snapshot, row, refundedAmounts)) {
                            conflicts.add((String) row.values[0]);
                            counts.conflicts++;
                            continue;
                        }
                        if (commit) db.insertOrThrow(table.name, null, row.insertValues());
                        counts.inserts++;
                        if (table == TRANSACTIONS) counts.transactionInserts++;
                    }
                }
                if (commit) {
                    restoreGameExtension(db, snapshot);
                    if (snapshot.metaJson != null && !snapshot.metaJson.isEmpty()) {
                        WorldAdventureEngine.importMetaJson(context, snapshot.metaJson);
                    }
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } catch (SQLiteException e) {
            throw new IOException("가계부 데이터에 반영하지 못했습니다. 다시 시도해 주세요.");
        }
        return new RestoreResult(counts);
    }

    private static void restoreGameExtension(SQLiteDatabase db, Snapshot snapshot) {
        if (!snapshot.hasGameProfile && snapshot.gameInventory.isEmpty() && snapshot.gameRewards.isEmpty()) return;
        SsmGameEngine.ensureSchema(db);
        if (snapshot.hasGameProfile) {
            int curXp = 0;
            int curCoins = 0;
            try (Cursor c = db.rawQuery("SELECT total_xp, coin_balance FROM player_profile WHERE player_id=?",
                    new String[]{SsmGameEngine.PLAYER_ID})) {
                if (c.moveToFirst()) {
                    curXp = c.getInt(0);
                    curCoins = c.getInt(1);
                }
            }
            int mergedXp = Math.max(curXp, snapshot.gameTotalXp);
            int mergedCoins = Math.max(curCoins, snapshot.gameCoins);
            int mergedLevel = SsmGameEngine.computeLevelProgress(mergedXp)[0];
            ContentValues pv = new ContentValues();
            pv.put("total_xp", mergedXp);
            pv.put("level", mergedLevel);
            pv.put("coin_balance", mergedCoins);
            pv.put("selected_world", snapshot.gameWorld);
            pv.put("updated_at", System.currentTimeMillis());
            db.update("player_profile", pv, "player_id=?", new String[]{SsmGameEngine.PLAYER_ID});
        }
        for (Object[] item : snapshot.gameInventory) {
            ContentValues cv = new ContentValues();
            cv.put("item_id", (String) item[0]);
            cv.put("acquired_at", (Long) item[1]);
            cv.put("source", (String) item[2]);
            db.insertWithOnConflict("game_inventory", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        }
        for (Object[] eq : snapshot.gameEquipped) {
            ContentValues cv = new ContentValues();
            cv.put("slot", (String) eq[0]);
            cv.put("item_id", (String) eq[1]);
            cv.put("equipped_at", (Long) eq[2]);
            db.insertWithOnConflict("game_equipped", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
        for (Object[] rw : snapshot.gameRewards) {
            ContentValues cv = new ContentValues();
            cv.put("reward_event_id", (String) rw[0]);
            cv.put("reward_type", (String) rw[1]);
            cv.put("xp_amount", (Integer) rw[2]);
            cv.put("coin_amount", (Integer) rw[3]);
            cv.put("reward_period", (String) rw[4]);
            cv.put("status", (String) rw[5]);
            cv.put("created_at", (Long) rw[6]);
            db.insertWithOnConflict("reward_ledger", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    private static boolean hasPendingRemoteDeletion(SQLiteDatabase db, Row row) {
        try (Cursor cursor = db.query("delete_queue", new String[]{"transaction_id"}, REMOTE.where,
                row.keyArguments(), null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    private static boolean reserveRefund(SQLiteDatabase db, Snapshot snapshot, Row row,
                                         Map<String, Long> refundedAmounts) {
        String parent = row.parent();
        Row original = snapshot.transactionsById.get(parent);
        if (!"expense".equals(original.text("kind")) || row.number("occurred_at") < original.number("occurred_at")) {
            return false;
        }
        long refunded = refundedAmounts.computeIfAbsent(parent, key -> {
            try (Cursor cursor = db.rawQuery("SELECT COALESCE(SUM(amount),0) FROM transactions "
                    + "WHERE original_transaction_id=? AND kind='refund' AND deleted_at=0 AND status='confirmed'",
                    new String[]{key})) {
                return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
            }
        });
        long amount = row.number("amount");
        if (amount > original.number("amount") - refunded) return false;
        refundedAmounts.put(parent, refunded + amount);
        return true;
    }

    private static IOException invalidFile() { return new IOException(INVALID_FILE); }

    public static final class RestorePreview {
        public final int transactionCount;
        public final long expenseTotal;
        public final long incomeTotal;
        public final long refundTotal;
        public final int insertCount;
        public final int insertedTransactionCount;
        public final int duplicateCount;
        public final int conflictCount;
        public final int remoteIdentityCount;
        private final Snapshot snapshot;

        private RestorePreview(Snapshot snapshot, RestoreResult result) {
            this.snapshot = snapshot;
            transactionCount = snapshot.rows.get(TRANSACTIONS).size();
            expenseTotal = snapshot.expenses;
            incomeTotal = snapshot.income;
            refundTotal = snapshot.refunds;
            insertCount = result.insertedCount;
            insertedTransactionCount = result.insertedTransactionCount;
            duplicateCount = result.duplicateCount;
            conflictCount = result.conflictCount;
            remoteIdentityCount = snapshot.rows.get(REMOTE).size();
        }
    }

    public static final class RestoreResult {
        public final int insertedCount;
        public final int insertedTransactionCount;
        public final int duplicateCount;
        public final int conflictCount;

        private RestoreResult(MergeCounts counts) {
            insertedCount = counts.inserts;
            insertedTransactionCount = counts.transactionInserts;
            duplicateCount = counts.duplicates;
            conflictCount = counts.conflicts;
        }
    }

    private static final class MergeCounts {
        int inserts;
        int transactionInserts;
        int duplicates;
        int conflicts;
    }

    private static final class Snapshot {
        final Map<Table, List<Row>> rows = new HashMap<>();
        final Map<String, Row> transactionsById = new LinkedHashMap<>();
        boolean hasGameProfile;
        int gameTotalXp;
        int gameCoins;
        String gameWorld = SsmGameEngine.WORLDS.get(0).id();
        final List<Object[]> gameInventory = new ArrayList<>();
        final List<Object[]> gameEquipped = new ArrayList<>();
        final List<Object[]> gameRewards = new ArrayList<>();
        String metaJson;
        long expenses;
        long income;
        long refunds;

        void validateRelationships() throws IOException {
            List<Row> transactions = rows.get(TRANSACTIONS);
            Map<String, List<Row>> children = new HashMap<>();
            ArrayDeque<Row> ready = new ArrayDeque<>();
            for (Row row : transactions) transactionsById.put((String) row.values[0], row);
            for (Row row : transactions) {
                String parent = row.parent();
                if (parent == null) {
                    ready.add(row);
                } else {
                    if (!transactionsById.containsKey(parent)) throw invalidFile();
                    children.computeIfAbsent(parent, ignored -> new ArrayList<>()).add(row);
                }
            }
            List<Row> ordered = new ArrayList<>(transactions.size());
            while (!ready.isEmpty()) {
                Row row = ready.removeFirst();
                ordered.add(row);
                List<Row> childRows = children.get((String) row.values[0]);
                if (childRows != null) ready.addAll(childRows);
            }
            if (ordered.size() != transactions.size()) throw invalidFile();
            rows.put(TRANSACTIONS, ordered);
            for (Table table : List.of(EVENTS, HISTORY, REMOTE)) {
                for (Row row : rows.get(table)) {
                    if (!transactionsById.containsKey(row.parent())) throw invalidFile();
                    if (table == EVENTS && !transactionsById.containsKey(row.text("owner_transaction_id"))) {
                        throw invalidFile();
                    }
                }
            }
        }

        void calculateTotals() throws IOException {
            try {
                for (Row row : rows.get(TRANSACTIONS)) {
                    if (!row.includedInTotals()) continue;
                    long amount = row.number("amount");
                    switch (row.text("kind")) {
                        case "expense":
                            expenses = Math.addExact(expenses, amount);
                            break;
                        case "income":
                            income = Math.addExact(income, amount);
                            break;
                        case "refund":
                            Row original = transactionsById.get(row.parent());
                            if (original != null && original.includedInTotals()
                                    && "expense".equals(original.text("kind"))) {
                                refunds = Math.addExact(refunds, amount);
                            }
                            break;
                        default:
                            break;
                    }
                }
            } catch (ArithmeticException e) {
                throw invalidFile();
            }
        }
    }

    private static final class Table {
        final String name;
        final String[] columns;
        final boolean[] integers;
        final int keySize;
        final String where;
        final String order;

        Table(String name, int keySize, String columnNames, String integerNames) {
            this.name = name;
            this.columns = columnNames.split(" ");
            this.keySize = keySize;
            Set<String> integerColumns = Set.of(integerNames.split(" "));
            this.integers = new boolean[columns.length];
            String[] conditions = new String[keySize];
            for (int i = 0; i < columns.length; i++) {
                integers[i] = integerColumns.contains(columns[i]);
            }
            for (int i = 0; i < keySize; i++) conditions[i] = columns[i] + "=?";
            where = String.join(" AND ", conditions);
            order = name.equals("edit_history") ? "id" : String.join(",", Arrays.copyOf(columns, keySize));
        }

        Row readCursor(Cursor cursor) throws IOException {
            Object[] values = new Object[columns.length];
            for (int i = 0; i < columns.length; i++) {
                int type = cursor.getType(i);
                if (integers[i] && type == Cursor.FIELD_TYPE_INTEGER) {
                    values[i] = cursor.getLong(i);
                } else if (!integers[i] && type == Cursor.FIELD_TYPE_STRING) {
                    values[i] = cursor.getString(i);
                } else if (integers[i] || type != Cursor.FIELD_TYPE_NULL) {
                    throw invalidFile();
                }
            }
            return new Row(this, values);
        }
    }

    private static final class Row {
        final Table table;
        final Object[] values;

        Row(Table table, Object[] values) {
            this.table = table;
            this.values = values;
        }

        String parent() {
            if (table == TRANSACTIONS) return text("original_transaction_id");
            if (table == EVENTS) return (String) values[1];
            if (table == HISTORY || table == REMOTE) return (String) values[0];
            return null;
        }

        boolean includedInTotals() {
            return "confirmed".equals(text("status")) && number("deleted_at") == 0 && number("excluded") == 0;
        }

        boolean isConfirmedRefund() {
            return table == TRANSACTIONS && "refund".equals(text("kind"))
                    && "confirmed".equals(text("status")) && number("deleted_at") == 0;
        }

        String text(String column) { return (String) values[Arrays.asList(table.columns).indexOf(column)]; }
        long number(String column) { return (long) values[Arrays.asList(table.columns).indexOf(column)]; }

        List<Object> key() { return Arrays.asList(Arrays.copyOf(values, table.keySize)); }

        String[] keyArguments() {
            String[] arguments = new String[table.keySize];
            for (int i = 0; i < arguments.length; i++) arguments[i] = values[i].toString();
            return arguments;
        }

        boolean matches(Row current) {
            int length = values.length;
            if (table == TRANSACTIONS) length -= 3; // Local timestamps and sync revision.
            if (table == RULES || table == REMOTE) length--; // Last update metadata.
            for (int i = 0; i < length; i++) {
                if (!Objects.equals(values[i], current.values[i])) return false;
            }
            return true;
        }

        ContentValues insertValues() {
            ContentValues content = new ContentValues();
            for (int i = 0; i < values.length; i++) {
                if (table.integers[i]) {
                    content.put(table.columns[i], (Long) values[i]);
                } else {
                    content.put(table.columns[i], (String) values[i]);
                }
            }
            if (table == REMOTE) content.put("status", "paused");
            return content;
        }
    }

    private static final class BoundedBuffer extends OutputStream {
        private final int limit;
        private byte[] storage = new byte[8192];
        private int size;

        BoundedBuffer(int limit) { this.limit = limit; }

        int size() { return size; }
        byte[] buffer() { return storage; }

        void erase() { Arrays.fill(storage, (byte) 0); }

        @Override public void write(int value) throws IOException {
            reserve(1);
            storage[size++] = (byte) value;
        }

        @Override public void write(byte[] bytes, int offset, int length) throws IOException {
            reserve(length);
            System.arraycopy(bytes, offset, storage, size, length);
            size += length;
        }

        private void reserve(int additionalBytes) throws IOException {
            if (additionalBytes > limit - size) throw new IOException(LIMIT_EXCEEDED);
            int required = size + additionalBytes;
            if (required <= storage.length) return;
            byte[] previous = storage;
            storage = Arrays.copyOf(previous, Math.min(limit, Math.max(required, previous.length * 2)));
            Arrays.fill(previous, (byte) 0);
        }
    }
}
