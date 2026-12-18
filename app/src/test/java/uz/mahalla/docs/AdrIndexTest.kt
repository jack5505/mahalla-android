package uz.mahalla.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Номер ADR однозначно указывает на документ — только если он не повторяется
 * и таблица `README.md` не расходится с файлами на диске (issue #452: два
 * файла под 0009 в `main`, push-ADR не было в таблице).
 */
class AdrIndexTest {

    @Test
    fun `adr numbers are unique`() {
        val byNumber = adrFiles().groupBy { it.number }
        val duplicates = byNumber.filterValues { it.size > 1 }

        assertTrue(
            "номер встречается у нескольких файлов: " +
                duplicates.mapValues { (_, files) -> files.map(AdrFile::name) },
            duplicates.isEmpty(),
        )
    }

    @Test
    fun `every adr file is listed in README`() {
        val fileNumbers = adrFiles().map { it.number }.toSet()
        val tableNumbers = readmeRows().map { it.number }.toSet()

        assertEquals(
            "в файлах есть номера, которых нет в таблице README.md",
            emptySet<String>(),
            fileNumbers - tableNumbers,
        )
    }

    @Test
    fun `every README row points to an existing file`() {
        val fileNames = adrFiles().map { it.name }.toSet()
        val rows = readmeRows()

        val missing = rows.filter { it.fileName !in fileNames }
        assertTrue(
            "строка таблицы README.md ссылается на несуществующий файл: " +
                missing.map { it.number },
            missing.isEmpty(),
        )

        assertEquals(
            "в таблице README.md есть лишние номера — файла с таким номером нет",
            emptySet<String>(),
            rows.map { it.number }.toSet() - adrFiles().map { it.number }.toSet(),
        )
    }

    /**
     * Без этой проверки строка с номером 0009, ссылающаяся на файл
     * 0010-....md, прошла бы обе проверки выше (номер есть, файл есть) —
     * номер строки сверяется с её же ссылкой только здесь.
     */
    @Test
    fun `README row number matches the number in its own link`() {
        val mismatched = readmeRows().filter { row ->
            FILE_NAME.matchEntire(row.fileName)?.groupValues?.get(1) != row.number
        }

        assertTrue(
            "номер строки README.md не совпадает с номером в её же ссылке: " +
                mismatched.map { "${it.number} -> ${it.fileName}" },
            mismatched.isEmpty(),
        )
    }

    /**
     * Номер в заголовке файла (`# NNNN. ...`) — то, что видит читатель
     * документа; без этой проверки переименование файла без правки
     * заголовка прошло бы все остальные тесты незамеченным.
     */
    @Test
    fun `file header number matches its filename`() {
        val mismatched = adrFiles().filter { file ->
            val header = File(adrDir(), file.name).readLines().firstOrNull { it.isNotBlank() }.orEmpty()
            HEADER.find(header)?.groupValues?.get(1) != file.number
        }

        assertTrue(
            "заголовок файла не совпадает с номером в имени файла: " +
                mismatched.map(AdrFile::name),
            mismatched.isEmpty(),
        )
    }

    private data class AdrFile(val number: String, val name: String)

    private data class ReadmeRow(val number: String, val fileName: String)

    private fun adrFiles(): List<AdrFile> =
        adrDir().listFiles { file -> file.isFile && file.name != "README.md" }
            .orEmpty()
            .mapNotNull { file ->
                FILE_NAME.matchEntire(file.name)?.let { match ->
                    AdrFile(number = match.groupValues[1], name = file.name)
                }
            }

    private fun readmeRows(): List<ReadmeRow> =
        File(adrDir(), "README.md").readLines().mapNotNull { line ->
            README_ROW.find(line)?.let { match ->
                ReadmeRow(number = match.groupValues[1], fileName = match.groupValues[2])
            }
        }

    /**
     * Рабочая директория Gradle-тестов — папка модуля, но при запуске из
     * корня репозитория путь другой; проверяем оба (см. `StringResourceParityTest`).
     */
    private fun adrDir(): File =
        listOf(File("../docs/adr"), File("docs/adr"))
            .firstOrNull(File::exists)
            ?: error("Не найден docs/adr (cwd=${File("").absolutePath})")

    private companion object {
        val FILE_NAME = Regex("""(\d{4})-.+\.md""")
        val README_ROW = Regex("""^\|\s*\[(\d{4})]\((\S+?)\)\s*\|""")
        val HEADER = Regex("""^#\s*(\d{4})\.""")
    }
}
