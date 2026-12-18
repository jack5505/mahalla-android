package uz.mahalla.data.network.contract

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Сверка `docs/API-CONTRACT.md` с аннотациями Retrofit в `*Api.kt` (issue #450).
 *
 * AGENTS.md требует обновлять документ в том же PR, где меняется эндпоинт, но
 * машинно это не проверялось — документ отстал (`GET promotions/check` не
 * попал в таблицу `PromotionsApi`, issue #180). Тест читает оба источника и
 * краснеет в обе стороны: путь есть в коде, но не в документе, и путь есть в
 * документе, но не в коде — выдуманная ручка.
 *
 * Query-часть пути (`?page&size`) отбрасывается с обеих сторон: в таблицах
 * документа она иногда дописана для наглядности, в аннотациях Retrofit её не
 * бывает — `@Query` объявлены отдельно от пути.
 */
class ApiContractDocTest {

    @Test
    fun `every Retrofit endpoint is documented in API-CONTRACT`() {
        val code = codeEndpoints()
        val undocumented = code.keys - docEndpoints()

        assertEquals(
            "в *Api.kt есть ручка, которой нет в таблицах docs/API-CONTRACT.md " +
                "— документ отстал от кода (AGENTS.md: 'Изменился эндпоинт — " +
                "обнови docs/API-CONTRACT.md в том же PR'). Расхождения:\n" +
                undocumented.sorted().joinToString("\n") { endpoint ->
                    val files = code.getValue(endpoint).joinToString(", ") { it.name }
                    "  $endpoint — $files"
                },
            emptySet<String>(),
            undocumented,
        )
    }

    @Test
    fun `every API-CONTRACT row exists in the Retrofit interfaces`() {
        val invented = docEndpoints() - codeEndpoints().keys

        assertEquals(
            "в таблице docs/API-CONTRACT.md есть путь, которого не зовёт ни один " +
                "*Api.kt, — либо выдуманная ручка, либо документ не почистили " +
                "после удаления эндпоинта. Расхождения:\n" +
                invented.sorted().joinToString("\n") { "  $it" },
            emptySet<String>(),
            invented,
        )
    }

    /** Ключ — "МЕТОД путь", значение — все `*Api.kt`, где он встретился (бывают дубли, например `orders/{orderId}`). */
    private fun codeEndpoints(): Map<String, List<File>> {
        val result = mutableMapOf<String, MutableList<File>>()
        apiFiles().forEach { file ->
            val text = file.readText()
            RETROFIT_ANNOTATION.findAll(text).forEach { match ->
                val (method, path) = match.destructured
                result.getOrPut("$method $path") { mutableListOf() }.add(file)
            }
        }
        return result
    }

    private fun docEndpoints(): Set<String> =
        DOC_TABLE_ROW.findAll(contractDoc().readText())
            .map { match ->
                val (method, rawPath) = match.destructured
                "$method ${rawPath.substringBefore('?')}"
            }
            .toSet()

    /** Рабочая директория Gradle-тестов — папка модуля, но запуск из корня репозитория даёт другой путь. */
    private fun apiFiles(): List<File> {
        val sourceRoot = listOf(File("src/main"), File("app/src/main"))
            .firstOrNull(File::exists)
            ?: error("не нашёл src/main (cwd=${File("").absolutePath})")
        return sourceRoot.walkTopDown().filter { it.isFile && it.name.endsWith("Api.kt") }.toList()
    }

    private fun contractDoc(): File =
        listOf(File("docs/API-CONTRACT.md"), File("../docs/API-CONTRACT.md"))
            .firstOrNull(File::exists)
            ?: error("не нашёл docs/API-CONTRACT.md (cwd=${File("").absolutePath})")

    private companion object {
        val RETROFIT_ANNOTATION = Regex("@(GET|POST|PUT|DELETE|PATCH)\\(\"([^\"]+)\"\\)")
        val DOC_TABLE_ROW = Regex("(?m)^\\|\\s*(GET|POST|PUT|DELETE|PATCH)\\s*\\|\\s*`([^`]+)`")
    }
}
