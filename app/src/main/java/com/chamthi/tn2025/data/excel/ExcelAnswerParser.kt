package com.chamthi.tn2025.data.excel

import com.chamthi.tn2025.data.db.KeyCode
import com.chamthi.tn2025.util.AppLogger
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.text.Normalizer
import java.util.UUID
import java.util.zip.ZipInputStream

object ExcelAnswerParser {

    private val TRUE_TOKENS = setOf("D", "TRUE", "T", "1", "DUNG", "CO")
    private val FALSE_TOKENS = setOf("S", "SAI", "FALSE", "F", "0", "KHONG")

    private fun stripAccentsUpper(input: String): String {
        val norm = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .uppercase()
    }

    private fun parseBool(raw: String): Boolean? {
        val token = stripAccentsUpper(raw)
        if (token.isEmpty()) return null
        return when (token) {
            in TRUE_TOKENS -> true
            in FALSE_TOKENS -> false
            else -> {
                AppLogger.log("Nạp Excel/CSV: Bỏ qua giá trị Phần II không hợp lệ '$raw'")
                null
            }
        }
    }

    fun parseExcelOrCsv(inputStream: InputStream, fileName: String, quizId: String): List<KeyCode> {
        val lower = fileName.lowercase()
        return if (lower.endsWith(".csv") || lower.endsWith(".txt")) {
            parseCsv(inputStream, quizId)
        } else {
            val rawBytes = inputStream.readBytes()
            if (rawBytes.size >= 4 && rawBytes[0] == 0xD0.toByte() && rawBytes[1] == 0xCF.toByte()) {
                throw IllegalArgumentException("Định dạng .xls cũ không được hỗ trợ. Vui lòng lưu lại thành .xlsx hoặc .csv!")
            }
            parseXlsx(ByteArrayInputStream(rawBytes), quizId)
        }
    }

    /**
     * Parse file Excel (.xlsx) thông minh bậc nhất:
     * 1. Hỗ trợ dạng 3 Sheet riêng biệt (Phần I, Phần II, Phần III tách rời - số câu tùy biến không giới hạn)
     * 2. Hỗ trợ dạng 1 Sheet duy nhất (gộp chung các phần)
     * 3. Hỗ trợ file trộn đề cũ Dap_an_excel_app_QM_2025.xlsx
     */
    fun parseXlsx(inputStream: InputStream, quizId: String): List<KeyCode> {
        var sharedStringsBytes: ByteArray? = null
        var workbookBytes: ByteArray? = null
        var relsBytes: ByteArray? = null
        val sheetEntries = mutableMapOf<String, ByteArray>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "xl/sharedStrings.xml" -> sharedStringsBytes = zip.readBytes()
                    name == "xl/workbook.xml" -> workbookBytes = zip.readBytes()
                    name == "xl/_rels/workbook.xml.rels" -> relsBytes = zip.readBytes()
                    name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                        sheetEntries[name] = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (sheetEntries.isEmpty()) {
            AppLogger.log("Nạp Excel: Không tìm thấy sheet nào trong file zip!")
            return emptyList()
        }

        val sharedStrings = parseSharedStrings(sharedStringsBytes)
        AppLogger.log("Nạp Excel: Tìm thấy ${sheetEntries.size} sheet(s), ${sharedStrings.size} chuỗi văn bản dùng chung")

        // Kiểm tra xem file có cấu trúc nhiều Sheet (Phần I, Phần II, Phần III) hay không
        if (sheetEntries.size > 1) {
            val threeSheetResult = parseMultiSheetXlsx(workbookBytes, relsBytes, sheetEntries, sharedStrings, quizId)
            if (threeSheetResult.isNotEmpty()) {
                AppLogger.log("Nạp Excel đa sheet thành công: ${threeSheetResult.size} mã đề")
                return threeSheetResult
            }
        }

        // Mặc định: Phân tích theo dạng 1 Sheet đơn
        val primarySheetBytes = sheetEntries["xl/worksheets/sheet1.xml"] ?: sheetEntries.values.first()
        val singleSheetResult = parseSingleSheetXml(primarySheetBytes, sharedStrings, quizId)
        AppLogger.log("Nạp Excel đơn sheet: ${singleSheetResult.size} mã đề")
        return singleSheetResult
    }

    /**
     * Xử lý trường hợp file có 3 Sheet riêng biệt:
     * - Sheet 1: Phần I (Trắc nghiệm ABCD - bao nhiêu câu tùy ý: 12, 18, 40, 50, 60...)
     * - Sheet 2: Phần II (Đúng/Sai: 1a, 1b, 1c, 1d, 2a...)
     * - Sheet 3: Phần III (Trả lời ngắn: Câu 1, Câu 2...)
     */
    private fun parseMultiSheetXlsx(
        workbookBytes: ByteArray?,
        relsBytes: ByteArray?,
        sheetEntries: Map<String, ByteArray>,
        sharedStrings: List<String>,
        quizId: String
    ): List<KeyCode> {
        val sheetNameMap = mutableMapOf<String, String>()

        if (workbookBytes != null && relsBytes != null) {
            val relMap = parseRelationships(relsBytes)
            sheetNameMap.putAll(parseWorkbookSheets(workbookBytes, relMap))
        }

        // Đảm bảo ánh xạ dự phòng theo tên sheet chuẩn nếu workbook.xml mapping bị thiếu
        if (sheetNameMap["p1"] == null && sheetEntries.containsKey("xl/worksheets/sheet1.xml")) {
            sheetNameMap["p1"] = "xl/worksheets/sheet1.xml"
        }
        if (sheetNameMap["p2"] == null && sheetEntries.containsKey("xl/worksheets/sheet2.xml")) {
            sheetNameMap["p2"] = "xl/worksheets/sheet2.xml"
        }
        if (sheetNameMap["p3"] == null && sheetEntries.containsKey("xl/worksheets/sheet3.xml")) {
            sheetNameMap["p3"] = "xl/worksheets/sheet3.xml"
        }

        AppLogger.log("Ánh xạ sheet: P1=${sheetNameMap["p1"]}, P2=${sheetNameMap["p2"]}, P3=${sheetNameMap["p3"]}")

        if (!sheetNameMap.containsKey("p1") && !sheetNameMap.containsKey("p2") && !sheetNameMap.containsKey("p3")) {
            return emptyList()
        }

        val keyCodesMap = mutableMapOf<String, KeyCodeBuilder>()

        fun getBuilder(code: String): KeyCodeBuilder {
            val normalized = normalizeCode(code)
            return keyCodesMap.getOrPut(normalized) { KeyCodeBuilder(normalized) }
        }

        val regexDigit = Regex("""\d+""")
        val regexP2 = Regex("""(?:câu\s*)?(\d+)\s*[._-]?\s*([a-dA-D])""", RegexOption.IGNORE_CASE)

        // 1. Đọc Sheet Phần I
        sheetNameMap["p1"]?.let { targetPath ->
            sheetEntries[targetPath]?.let { xmlBytes ->
                val rows = parseSheetRows(xmlBytes, sharedStrings)
                if (rows.isNotEmpty()) {
                    val header = rows[0]
                    val colMap = mutableMapOf<String, Int>()
                    for ((col, h) in header) {
                        if (col == "A") continue
                        regexDigit.find(h)?.let { colMap[col] = it.value.toInt() }
                    }
                    for (i in 1 until rows.size) {
                        val row = rows[i]
                        val code = row["A"]?.trim() ?: continue
                        if (code.isEmpty() || code.lowercase().contains("mã đề")) continue
                        val b = getBuilder(code)
                        for ((col, q) in colMap) {
                            val ans = row[col]?.trim()?.uppercase() ?: ""
                            if (ans.isNotEmpty()) b.part1Keys[q] = ans
                        }
                    }
                }
            }
        }

        // 2. Đọc Sheet Phần II (Đúng/Sai)
        sheetNameMap["p2"]?.let { targetPath ->
            sheetEntries[targetPath]?.let { xmlBytes ->
                val rows = parseSheetRows(xmlBytes, sharedStrings)
                AppLogger.log("Sheet P2 ($targetPath) có ${rows.size} hàng dữ liệu")
                if (rows.isNotEmpty()) {
                    val headerIdx = (0 until minOf(3, rows.size)).firstOrNull { idx ->
                        rows[idx].values.any { regexP2.containsMatchIn(it) }
                    } ?: 0
                    val header = rows[headerIdx]
                    val colMap = mutableMapOf<String, Pair<Int, String>>()
                    for ((col, h) in header) {
                        if (col == "A") continue
                        regexP2.find(h)?.let {
                            colMap[col] = Pair(it.groupValues[1].toInt(), it.groupValues[2].lowercase())
                        }
                    }
                    AppLogger.log("Sheet P2 nhận diện được ${colMap.size} cột câu hỏi: $colMap")
                    for (i in (headerIdx + 1) until rows.size) {
                        val row = rows[i]
                        val code = row["A"]?.trim() ?: continue
                        if (code.isEmpty() || code.lowercase().contains("mã đề")) continue
                        val b = getBuilder(code)
                        for ((col, pair) in colMap) {
                            val ans = row[col]?.trim() ?: ""
                            val parsed = parseBool(ans)
                            if (parsed != null) {
                                val subMap = b.part2Keys.getOrPut(pair.first) { mutableMapOf() }
                                subMap[pair.second] = parsed
                            }
                        }
                    }
                }
            }
        }

        // 3. Đọc Sheet Phần III (Trả lời ngắn)
        sheetNameMap["p3"]?.let { targetPath ->
            sheetEntries[targetPath]?.let { xmlBytes ->
                val rows = parseSheetRows(xmlBytes, sharedStrings)
                if (rows.isNotEmpty()) {
                    val header = rows[0]
                    val colMap = mutableMapOf<String, Int>()
                    for ((col, h) in header) {
                        if (col == "A") continue
                        regexDigit.find(h)?.let { colMap[col] = it.value.toInt() }
                    }
                    for (i in 1 until rows.size) {
                        val row = rows[i]
                        val code = row["A"]?.trim() ?: continue
                        if (code.isEmpty() || code.lowercase().contains("mã đề")) continue
                        val b = getBuilder(code)
                        for ((col, q) in colMap) {
                            val ans = row[col]?.trim() ?: ""
                            if (ans.isNotEmpty()) b.part3Keys[q] = cleanP3Key(ans)
                        }
                    }
                }
            }
        }

        for (b in keyCodesMap.values) {
            AppLogger.log("Mã đề ${b.code}: P1=${b.part1Keys.size} câu, P2=${b.part2Keys.size} câu, P3=${b.part3Keys.size} câu")
        }

        return keyCodesMap.values.map { b ->
            KeyCode(
                id = UUID.randomUUID().toString(),
                quizId = quizId,
                code = b.code,
                part1Keys = b.part1Keys,
                part2Keys = b.part2Keys,
                part3Keys = b.part3Keys
            )
        }
    }

    private class KeyCodeBuilder(val code: String) {
        val part1Keys = mutableMapOf<Int, String>()
        val part2Keys = mutableMapOf<Int, MutableMap<String, Boolean>>()
        val part3Keys = mutableMapOf<Int, String>()
    }

    /**
     * Làm sạch đáp án Phần III đọc từ Excel: Excel thường lưu số thực dạng "7.2999999999999998"
     * hoặc "5.0" -> chuẩn hóa thành "7.3", "5". Chuỗi không phải số giữ nguyên.
     */
    private fun cleanP3Key(raw: String): String {
        val t = raw.trim()
        val v = t.replace(",", ".").toDoubleOrNull() ?: return t
        return try {
            java.math.BigDecimal(v).setScale(6, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        } catch (_: Exception) {
            t
        }
    }

    private fun normalizeCode(codeRaw: String): String {
        val c = codeRaw.trim()
        return when (c.length) {
            1 -> "00$c"
            2 -> "0$c"
            else -> c
        }
    }

    private fun parseRelationships(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = parser.getAttributeValue(null, "Id") ?: ""
                val target = parser.getAttributeValue(null, "Target") ?: ""
                if (id.isNotEmpty() && target.isNotEmpty()) {
                    var cleanTarget = target.replace("/xl/", "").trimStart('/')
                    if (!cleanTarget.startsWith("xl/")) {
                        cleanTarget = "xl/$cleanTarget"
                    }
                    map[id] = cleanTarget
                }
            }
            eventType = parser.next()
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray, relMap: Map<String, String>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var eventType = parser.eventType
        var sheetIndex = 1
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = (parser.getAttributeValue(null, "name") ?: "").lowercase()
                var rId = ""
                for (i in 0 until parser.attributeCount) {
                    val attrName = parser.getAttributeName(i).lowercase()
                    if (attrName == "id" || attrName == "r:id" || attrName.endsWith(":id")) {
                        rId = parser.getAttributeValue(i)
                        break
                    }
                }
                val sheetIdAttr = parser.getAttributeValue(null, "sheetId") ?: ""
                var target = relMap[rId]
                if (target == null && sheetIdAttr.isNotEmpty()) {
                    target = relMap["rId$sheetIdAttr"]
                }
                if (target == null) {
                    target = "xl/worksheets/sheet$sheetIndex.xml"
                }

                val asciiCompact = stripAccentsUpper(name).lowercase().replace(" ", "")
                when {
                    asciiCompact.contains("3") || asciiCompact.contains("iii") || asciiCompact.contains("ngan") || asciiCompact.contains("dienso") -> map["p3"] = target
                    asciiCompact.contains("2") || asciiCompact.contains("ii") || asciiCompact.contains("dung") || asciiCompact.contains("sai") -> map["p2"] = target
                    asciiCompact.contains("1") || asciiCompact.contains("phan_i") || asciiCompact.contains("trac") || asciiCompact.contains("abcd") -> map["p1"] = target
                    sheetIndex == 1 -> map["p1"] = target
                    sheetIndex == 2 -> map["p2"] = target
                    sheetIndex == 3 -> map["p3"] = target
                }
                sheetIndex++
            }
            eventType = parser.next()
        }
        return map
    }

    private fun parseSheetRows(bytes: ByteArray, sharedStrings: List<String>): List<Map<String, String>> {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        val rows = mutableListOf<Map<String, String>>()
        var currentCells = mutableMapOf<String, String>()
        var currentCellRef = ""
        var currentCellType = ""
        var currentValue = StringBuilder()
        var insideV = false
        var insideT = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentCells = mutableMapOf()
                        "c" -> {
                            currentCellRef = parser.getAttributeValue(null, "r") ?: ""
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            currentValue.setLength(0)
                        }
                        "v" -> insideV = true
                        "t" -> insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideV || insideT) currentValue.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> insideV = false
                        "t" -> insideT = false
                        "c" -> {
                            val colLetter = currentCellRef.filter { it.isLetter() }.uppercase()
                            var rawVal = currentValue.toString().trim()
                            if (currentCellType == "s") {
                                val idx = rawVal.toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) {
                                    rawVal = sharedStrings[idx]
                                }
                            }
                            if (colLetter.isNotEmpty()) {
                                currentCells[colLetter] = rawVal
                            }
                        }
                        "row" -> {
                            if (currentCells.isNotEmpty()) rows.add(currentCells)
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return rows
    }

    /**
     * Parse dạng 1 Sheet đơn (cho file cũ hoặc file gộp chung)
     */
    private fun parseSingleSheetXml(bytes: ByteArray, sharedStrings: List<String>, quizId: String): List<KeyCode> {
        val rows = parseSheetRows(bytes, sharedStrings)
        if (rows.isEmpty()) return emptyList()

        var headerRowIdx = 0
        val regexP2 = Regex("""^(\d+)([a-dA-D])$""")
        val regexDigitOrCau = Regex("""^(?:câu\s*)?(\d+)$""", RegexOption.IGNORE_CASE)

        if (rows.size > 1) {
            val r1HasP2 = rows[0].values.any { regexP2.matches(it.trim()) }
            val r2HasP2 = rows[1].values.any { regexP2.matches(it.trim()) }
            if (!r1HasP2 && r2HasP2) {
                headerRowIdx = 1
            }
        }

        val headerRow = rows[headerRowIdx]
        val part1Cols = mutableMapOf<String, Int>()
        val part2Cols = mutableMapOf<String, Pair<Int, String>>()
        val part3Cols = mutableMapOf<String, Int>()

        var seenP2 = false
        for ((col, h) in headerRow) {
            if (col == "A") continue
            val headerText = h.trim()
            val mP2 = regexP2.find(headerText)
            val mDigit = regexDigitOrCau.find(headerText)

            if (mP2 != null) {
                seenP2 = true
                val qNum = mP2.groupValues[1].toInt()
                val subLetter = mP2.groupValues[2].lowercase()
                part2Cols[col] = Pair(qNum, subLetter)
            } else if (mDigit != null) {
                val qNum = mDigit.groupValues[1].toInt()
                if (!seenP2) {
                    part1Cols[col] = qNum
                } else {
                    part3Cols[col] = qNum
                }
            }
        }

        val resultList = mutableListOf<KeyCode>()
        for (i in (headerRowIdx + 1) until rows.size) {
            val cells = rows[i]
            val codeRaw = cells["A"]?.trim() ?: continue
            if (codeRaw.isEmpty() || codeRaw.lowercase().contains("mã đề")) continue

            val code = normalizeCode(codeRaw)

            val p1Map = mutableMapOf<Int, String>()
            for ((col, qNum) in part1Cols) {
                val ans = cells[col]?.trim()?.uppercase() ?: ""
                if (ans.isNotEmpty()) p1Map[qNum] = ans
            }

            val p2Map = mutableMapOf<Int, MutableMap<String, Boolean>>()
            for ((col, pair) in part2Cols) {
                val ans = cells[col]?.trim() ?: ""
                val parsed = parseBool(ans)
                if (parsed != null) {
                    val subMap = p2Map.getOrPut(pair.first) { mutableMapOf() }
                    subMap[pair.second] = parsed
                }
            }

            val p3Map = mutableMapOf<Int, String>()
            for ((col, qNum) in part3Cols) {
                val ans = cells[col]?.trim() ?: ""
                if (ans.isNotEmpty()) p3Map[qNum] = cleanP3Key(ans)
            }

            resultList.add(
                KeyCode(
                    id = UUID.randomUUID().toString(),
                    quizId = quizId,
                    code = code,
                    part1Keys = p1Map,
                    part2Keys = p2Map,
                    part3Keys = p3Map
                )
            )
        }
        return resultList
    }

    private fun parseSharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val list = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var eventType = parser.eventType
        val currentText = StringBuilder()
        var insideSi = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        insideSi = true
                        currentText.setLength(0)
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideSi) currentText.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        insideSi = false
                        list.add(currentText.toString())
                    }
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }

    private fun parseCsv(inputStream: InputStream, quizId: String): List<KeyCode> {
        val reader = BufferedReader(InputStreamReader(inputStream, "UTF-8"))
        val rawLines = reader.readLines().filter { it.isNotBlank() }
        val lines = rawLines.dropWhile { it.trim().removePrefix("\uFEFF").startsWith("sep=", ignoreCase = true) }
        if (lines.size < 2) return emptyList()

        val delimiter = if (lines[0].contains(";")) ';' else ','
        val headers = parseCsvLine(lines[0], delimiter).map { it.removePrefix("\uFEFF") }

        val part1Indices = mutableMapOf<Int, Int>()
        val part2Indices = mutableMapOf<Int, Pair<Int, String>>()
        val part3Indices = mutableMapOf<Int, Int>()

        var seenP2 = false
        val regexP2 = Regex("""^(\d+)([a-dA-D])$""")
        val regexDigitOrCau = Regex("""^(?:câu\s*)?(\d+)$""", RegexOption.IGNORE_CASE)

        for (col in 1 until headers.size) {
            val h = headers[col]
            val mP2 = regexP2.find(h)
            val mDigit = regexDigitOrCau.find(h)
            if (mP2 != null) {
                seenP2 = true
                part2Indices[col] = Pair(mP2.groupValues[1].toInt(), mP2.groupValues[2].lowercase())
            } else if (mDigit != null) {
                val qNum = mDigit.groupValues[1].toInt()
                if (!seenP2) {
                    part1Indices[col] = qNum
                } else {
                    part3Indices[col] = qNum
                }
            }
        }

        val resultList = mutableListOf<KeyCode>()
        for (r in 1 until lines.size) {
            val parts = parseCsvLine(lines[r], delimiter)
            if (parts.isEmpty()) continue
            val codeRaw = parts[0]
            if (codeRaw.isEmpty() || codeRaw.lowercase().contains("mã đề")) continue
            val code = normalizeCode(codeRaw)

            val p1Map = mutableMapOf<Int, String>()
            for ((col, qNum) in part1Indices) {
                if (col in parts.indices && parts[col].isNotEmpty()) {
                    p1Map[qNum] = parts[col].uppercase()
                }
            }

            val p2Map = mutableMapOf<Int, MutableMap<String, Boolean>>()
            for ((col, pair) in part2Indices) {
                if (col in parts.indices && parts[col].isNotEmpty()) {
                    val parsed = parseBool(parts[col])
                    if (parsed != null) {
                        val subMap = p2Map.getOrPut(pair.first) { mutableMapOf() }
                        subMap[pair.second] = parsed
                    }
                }
            }

            val p3Map = mutableMapOf<Int, String>()
            for ((col, qNum) in part3Indices) {
                if (col in parts.indices && parts[col].isNotEmpty()) {
                    p3Map[qNum] = cleanP3Key(parts[col])
                }
            }

            resultList.add(
                KeyCode(
                    id = UUID.randomUUID().toString(),
                    quizId = quizId,
                    code = code,
                    part1Keys = p1Map,
                    part2Keys = p2Map,
                    part3Keys = p3Map
                )
            )
        }
        return resultList
    }

    fun getSampleCsvContent(): String {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append("MÃ ĐỀ,Câu 1,Câu 2,Câu 3,Câu 4,Câu 5,Câu 6,Câu 7,Câu 8,Câu 9,Câu 10,Câu 11,Câu 12,1a,1b,1c,1d,2a,2b,2c,2d,Câu 1,Câu 2\n")
        sb.append("101,A,B,C,D,A,B,C,D,A,B,C,D,Đ,S,Đ,S,S,Đ,Đ,S,12.5,-3.4\n")
        sb.append("102,B,C,D,A,B,C,D,A,B,C,D,A,S,Đ,S,Đ,Đ,S,S,Đ,0.25,100\n")
        sb.append("103,C,D,A,B,C,D,A,B,C,D,A,B,Đ,Đ,S,S,S,S,Đ,Đ,-15,4.8\n")
        sb.append("104,D,A,B,C,D,A,B,C,D,A,B,C,S,S,Đ,Đ,Đ,Đ,S,S,25,-0.5\n")
        return sb.toString()
    }
}
