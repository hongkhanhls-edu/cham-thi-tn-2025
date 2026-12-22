package com.chamthi.tn2025.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Quiz(
    val id: String,
    val name: String,
    val templateId: String,
    val hasStdCode: Boolean,
    val numPart1: Int,
    val scorePerPart1: Double,
    val numPart2: Int,
    val scorePart2_1: Double,
    val scorePart2_2: Double,
    val scorePart2_3: Double,
    val scorePart2_4: Double,
    val numPart3: Int,
    val scorePerPart3: Double,
    val createdAt: String,
    val createdAtMs: Long = 0L
)

data class KeyCode(
    val id: String,
    val quizId: String,
    val code: String, // 3 chữ số: 101, 102...
    val part1Keys: Map<Int, String>, // Câu -> "A", "B"...
    val part2Keys: Map<Int, Map<String, Boolean>>, // Câu -> {"a": true, "b": false...}
    val part3Keys: Map<Int, String> // Câu -> "-12.5", "0.25"...
)

data class GradedStudent(
    val id: String,
    val quizId: String,
    val studentCode: String,
    val studentName: String,
    val keyCode: String,
    val scorePart1: Double,
    val scorePart2: Double,
    val scorePart3: Double,
    val totalScore: Double,
    val imagePath: String,
    val timestamp: Long
)

class QuizDatabaseHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, "chamthi2025.db", null, 2) {

    private val gson = Gson()

    companion object {
        fun getRawCounterpartFile(gradedFile: java.io.File): java.io.File {
            val name = gradedFile.name
            val rawName = if (name.startsWith("graded_")) {
                name.replaceFirst("graded_", "raw_")
            } else {
                "raw_$name"
            }
            return java.io.File(gradedFile.parentFile, rawName)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE quizzes (
                id TEXT PRIMARY KEY,
                name TEXT,
                template_id TEXT,
                has_std_code INTEGER,
                num_p1 INTEGER,
                score_p1 REAL,
                num_p2 INTEGER,
                score_p2_1 REAL,
                score_p2_2 REAL,
                score_p2_3 REAL,
                score_p2_4 REAL,
                num_p3 INTEGER,
                score_p3 REAL,
                created_at TEXT,
                created_at_ms INTEGER DEFAULT 0
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE key_codes (
                id TEXT PRIMARY KEY,
                quiz_id TEXT,
                code TEXT,
                p1_json TEXT,
                p2_json TEXT,
                p3_json TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE graded_students (
                id TEXT PRIMARY KEY,
                quiz_id TEXT,
                student_code TEXT,
                student_name TEXT,
                key_code TEXT,
                score_p1 REAL,
                score_p2 REAL,
                score_p3 REAL,
                total_score REAL,
                image_path TEXT,
                timestamp INTEGER
            )
        """.trimIndent())

        createIndexes(db)
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_key_codes_quiz_id ON key_codes(quiz_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_graded_quiz_id ON graded_students(quiz_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE quizzes ADD COLUMN created_at_ms INTEGER DEFAULT 0")
            } catch (_: Exception) {
            }
            // Backfill created_at_ms từ chuỗi created_at (dd/MM/yyyy HH:mm) cho dữ liệu cũ
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
            val updates = mutableListOf<Pair<String, Long>>()
            db.rawQuery("SELECT id, created_at FROM quizzes", null).use { c ->
                while (c.moveToNext()) {
                    val qid = c.getString(0) ?: continue
                    val rawDate = c.getString(1) ?: ""
                    val ms = try {
                        sdf.parse(rawDate)?.time ?: 0L
                    } catch (_: Exception) {
                        0L
                    }
                    if (ms > 0L) updates.add(qid to ms)
                }
            }
            for ((qid, ms) in updates) {
                val cv = ContentValues().apply { put("created_at_ms", ms) }
                db.update("quizzes", cv, "id = ?", arrayOf(qid))
            }
        }
        createIndexes(db)
    }

    // --- QUIZ OPERATIONS ---
    fun insertQuiz(quiz: Quiz) {
        val cv = ContentValues().apply {
            put("id", quiz.id)
            put("name", quiz.name)
            put("template_id", quiz.templateId)
            put("has_std_code", if (quiz.hasStdCode) 1 else 0)
            put("num_p1", quiz.numPart1)
            put("score_p1", quiz.scorePerPart1)
            put("num_p2", quiz.numPart2)
            put("score_p2_1", quiz.scorePart2_1)
            put("score_p2_2", quiz.scorePart2_2)
            put("score_p2_3", quiz.scorePart2_3)
            put("score_p2_4", quiz.scorePart2_4)
            put("num_p3", quiz.numPart3)
            put("score_p3", quiz.scorePerPart3)
            put("created_at", quiz.createdAt)
            put("created_at_ms", quiz.createdAtMs)
        }
        writableDatabase.insertWithOnConflict("quizzes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllQuizzes(): List<Quiz> {
        val list = mutableListOf<Quiz>()
        readableDatabase.rawQuery("SELECT * FROM quizzes ORDER BY created_at_ms DESC, rowid DESC", null).use { cursor ->
            val idxCreatedMs = cursor.getColumnIndex("created_at_ms")
            while (cursor.moveToNext()) {
                list.add(
                    Quiz(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        templateId = cursor.getString(cursor.getColumnIndexOrThrow("template_id")),
                        hasStdCode = cursor.getInt(cursor.getColumnIndexOrThrow("has_std_code")) == 1,
                        numPart1 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p1")),
                        scorePerPart1 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p1")),
                        numPart2 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p2")),
                        scorePart2_1 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_1")),
                        scorePart2_2 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_2")),
                        scorePart2_3 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_3")),
                        scorePart2_4 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_4")),
                        numPart3 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p3")),
                        scorePerPart3 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p3")),
                        createdAt = cursor.getString(cursor.getColumnIndexOrThrow("created_at")),
                        createdAtMs = if (idxCreatedMs >= 0) cursor.getLong(idxCreatedMs) else 0L
                    )
                )
            }
        }
        return list
    }

    fun getQuizById(quizId: String): Quiz? {
        var quiz: Quiz? = null
        readableDatabase.rawQuery("SELECT * FROM quizzes WHERE id = ?", arrayOf(quizId)).use { cursor ->
            val idxCreatedMs = cursor.getColumnIndex("created_at_ms")
            if (cursor.moveToFirst()) {
                quiz = Quiz(
                    id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                    name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                    templateId = cursor.getString(cursor.getColumnIndexOrThrow("template_id")),
                    hasStdCode = cursor.getInt(cursor.getColumnIndexOrThrow("has_std_code")) == 1,
                    numPart1 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p1")),
                    scorePerPart1 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p1")),
                    numPart2 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p2")),
                    scorePart2_1 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_1")),
                    scorePart2_2 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_2")),
                    scorePart2_3 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_3")),
                    scorePart2_4 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2_4")),
                    numPart3 = cursor.getInt(cursor.getColumnIndexOrThrow("num_p3")),
                    scorePerPart3 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p3")),
                    createdAt = cursor.getString(cursor.getColumnIndexOrThrow("created_at")),
                    createdAtMs = if (idxCreatedMs >= 0) cursor.getLong(idxCreatedMs) else 0L
                )
            }
        }
        return quiz
    }

    fun deleteQuiz(quizId: String) {
        val imagePaths = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT image_path FROM graded_students WHERE quiz_id = ?", arrayOf(quizId)).use { c ->
            while (c.moveToNext()) {
                val p = c.getString(0)
                if (!p.isNullOrEmpty()) imagePaths.add(p)
            }
        }
        for (path in imagePaths) {
            try {
                val f = java.io.File(path)
                if (f.exists()) f.delete()
                val rawF = getRawCounterpartFile(f)
                if (rawF.exists()) rawF.delete()
            } catch (_: Exception) {
            }
        }
        writableDatabase.delete("quizzes", "id = ?", arrayOf(quizId))
        writableDatabase.delete("key_codes", "quiz_id = ?", arrayOf(quizId))
        writableDatabase.delete("graded_students", "quiz_id = ?", arrayOf(quizId))
    }

    // --- KEY CODE (ĐÁP ÁN MÃ ĐỀ) OPERATIONS ---
    fun insertKeyCode(keyCode: KeyCode) {
        // Tự động cập nhật nếu mã đề này đã tồn tại trong bài thi
        val existing = getKeyCodeByCode(keyCode.quizId, keyCode.code)
        val targetId = existing?.id ?: keyCode.id
        val cv = ContentValues().apply {
            put("id", targetId)
            put("quiz_id", keyCode.quizId)
            put("code", keyCode.code)
            put("p1_json", gson.toJson(keyCode.part1Keys))
            put("p2_json", gson.toJson(keyCode.part2Keys))
            put("p3_json", gson.toJson(keyCode.part3Keys))
        }
        writableDatabase.insertWithOnConflict("key_codes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertKeyCodesBatch(keyCodes: List<KeyCode>) {
        if (keyCodes.isEmpty()) return
        val quizId = keyCodes.first().quizId
        val existingMap = getKeyCodes(quizId).associate { it.code to it.id }.toMutableMap()
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (kc in keyCodes) {
                val targetId = existingMap[kc.code] ?: kc.id
                existingMap[kc.code] = targetId
                val cv = ContentValues().apply {
                    put("id", targetId)
                    put("quiz_id", kc.quizId)
                    put("code", kc.code)
                    put("p1_json", gson.toJson(kc.part1Keys))
                    put("p2_json", gson.toJson(kc.part2Keys))
                    put("p3_json", gson.toJson(kc.part3Keys))
                }
                db.insertWithOnConflict("key_codes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getKeyCodes(quizId: String): List<KeyCode> {
        val list = mutableListOf<KeyCode>()
        readableDatabase.rawQuery("SELECT * FROM key_codes WHERE quiz_id = ?", arrayOf(quizId)).use { cursor ->
            val p1Type = object : TypeToken<Map<Int, String>>() {}.type
            val p2Type = object : TypeToken<Map<Int, Map<String, Boolean>>>() {}.type
            val p3Type = object : TypeToken<Map<Int, String>>() {}.type

            while (cursor.moveToNext()) {
                val p1Json = cursor.getString(cursor.getColumnIndexOrThrow("p1_json")) ?: "{}"
                val p2Json = cursor.getString(cursor.getColumnIndexOrThrow("p2_json")) ?: "{}"
                val p3Json = cursor.getString(cursor.getColumnIndexOrThrow("p3_json")) ?: "{}"

                list.add(
                    KeyCode(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        quizId = cursor.getString(cursor.getColumnIndexOrThrow("quiz_id")),
                        code = cursor.getString(cursor.getColumnIndexOrThrow("code")),
                        part1Keys = gson.fromJson(p1Json, p1Type) ?: emptyMap(),
                        part2Keys = gson.fromJson(p2Json, p2Type) ?: emptyMap(),
                        part3Keys = gson.fromJson(p3Json, p3Type) ?: emptyMap()
                    )
                )
            }
        }
        return list
    }

    fun getKeyCodeByCode(quizId: String, code: String): KeyCode? {
        var kc: KeyCode? = null
        readableDatabase.rawQuery("SELECT * FROM key_codes WHERE quiz_id = ? AND code = ?", arrayOf(quizId, code)).use { cursor ->
            if (cursor.moveToFirst()) {
                val p1Type = object : TypeToken<Map<Int, String>>() {}.type
                val p2Type = object : TypeToken<Map<Int, Map<String, Boolean>>>() {}.type
                val p3Type = object : TypeToken<Map<Int, String>>() {}.type

                val p1Json = cursor.getString(cursor.getColumnIndexOrThrow("p1_json")) ?: "{}"
                val p2Json = cursor.getString(cursor.getColumnIndexOrThrow("p2_json")) ?: "{}"
                val p3Json = cursor.getString(cursor.getColumnIndexOrThrow("p3_json")) ?: "{}"

                kc = KeyCode(
                    id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                    quizId = cursor.getString(cursor.getColumnIndexOrThrow("quiz_id")),
                    code = cursor.getString(cursor.getColumnIndexOrThrow("code")),
                    part1Keys = gson.fromJson(p1Json, p1Type) ?: emptyMap(),
                    part2Keys = gson.fromJson(p2Json, p2Type) ?: emptyMap(),
                    part3Keys = gson.fromJson(p3Json, p3Type) ?: emptyMap()
                )
            }
        }
        return kc
    }

    fun getKeyCodeById(id: String): KeyCode? {
        val cursor = readableDatabase.rawQuery("SELECT * FROM key_codes WHERE id = ?", arrayOf(id))
        var kc: KeyCode? = null
        if (cursor.moveToFirst()) {
            val p1Type = object : TypeToken<Map<Int, String>>() {}.type
            val p2Type = object : TypeToken<Map<Int, Map<String, Boolean>>>() {}.type
            val p3Type = object : TypeToken<Map<Int, String>>() {}.type

            val p1Json = cursor.getString(cursor.getColumnIndexOrThrow("p1_json")) ?: "{}"
            val p2Json = cursor.getString(cursor.getColumnIndexOrThrow("p2_json")) ?: "{}"
            val p3Json = cursor.getString(cursor.getColumnIndexOrThrow("p3_json")) ?: "{}"

            kc = KeyCode(
                id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                quizId = cursor.getString(cursor.getColumnIndexOrThrow("quiz_id")),
                code = cursor.getString(cursor.getColumnIndexOrThrow("code")),
                part1Keys = gson.fromJson(p1Json, p1Type) ?: emptyMap(),
                part2Keys = gson.fromJson(p2Json, p2Type) ?: emptyMap(),
                part3Keys = gson.fromJson(p3Json, p3Type) ?: emptyMap()
            )
        }
        cursor.close()
        return kc
    }

    fun deleteKeyCode(id: String) {
        writableDatabase.delete("key_codes", "id = ?", arrayOf(id))
    }

    // --- GRADED STUDENTS (BÀI ĐÃ CHẤM) OPERATIONS ---
    fun insertGradedStudent(item: GradedStudent) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("quiz_id", item.quizId)
            put("student_code", item.studentCode)
            put("student_name", item.studentName)
            put("key_code", item.keyCode)
            put("score_p1", item.scorePart1)
            put("score_p2", item.scorePart2)
            put("score_p3", item.scorePart3)
            put("total_score", item.totalScore)
            put("image_path", item.imagePath)
            put("timestamp", item.timestamp)
        }
        writableDatabase.insertWithOnConflict("graded_students", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getGradedStudents(quizId: String): List<GradedStudent> {
        val list = mutableListOf<GradedStudent>()
        val cursor = readableDatabase.rawQuery("SELECT * FROM graded_students WHERE quiz_id = ? ORDER BY timestamp DESC", arrayOf(quizId))
        while (cursor.moveToNext()) {
            list.add(
                GradedStudent(
                    id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                    quizId = cursor.getString(cursor.getColumnIndexOrThrow("quiz_id")),
                    studentCode = cursor.getString(cursor.getColumnIndexOrThrow("student_code")),
                    studentName = cursor.getString(cursor.getColumnIndexOrThrow("student_name")),
                    keyCode = cursor.getString(cursor.getColumnIndexOrThrow("key_code")),
                    scorePart1 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p1")),
                    scorePart2 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p2")),
                    scorePart3 = cursor.getDouble(cursor.getColumnIndexOrThrow("score_p3")),
                    totalScore = cursor.getDouble(cursor.getColumnIndexOrThrow("total_score")),
                    imagePath = cursor.getString(cursor.getColumnIndexOrThrow("image_path")),
                    timestamp = cursor.getLong(cursor.getColumnIndexOrThrow("timestamp"))
                )
            )
        }
        cursor.close()
        return list
    }

    fun deleteGradedStudent(id: String) {
        writableDatabase.delete("graded_students", "id = ?", arrayOf(id))
    }
}
