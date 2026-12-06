package breezy.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val TOOLS_NS = "http://schemas.android.com/tools"
private const val MATERIAL_BACKGROUND = "@drawable/widget_m3_background"

val pickerPreviewLayouts = mapOf(
    "day" to "widget_day_rectangle_card",
    "week" to "widget_week_card",
    "day_week" to "widget_day_week_rectangle_card",
    "clock_day_horizontal" to "widget_clock_day_horizontal_card",
    "clock_day_vertical" to "widget_clock_day_rectangle_card",
    "clock_day_details" to "widget_clock_day_details_card",
    "clock_day_week" to "widget_clock_day_week_card",
    "multi_city" to "widget_multi_city_horizontal_card",
    "text" to "widget_text",
    "material_you_forecast" to "widget_material_you_forecast_4x3"
)

@CacheableTask
abstract class WidgetPickerPreviewsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val widgetLayouts: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val trendSample: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val output = outputDirectory.dir("layout").get().asFile
        output.deleteRecursively()
        output.mkdirs()
        val sourceFiles = widgetLayouts.files.associateBy { it.nameWithoutExtension }
        pickerPreviewLayouts.forEach { (preview, layout) ->
            writePreview(sourceFiles.getValue(layout), output.resolve("widget_picker_preview_${preview}.xml"))
        }
        writePreview(trendSample.get().asFile, output.resolve("widget_picker_preview_trend_hourly.xml"))
        writePreview(
            trendSample.get().asFile,
            output.resolve("widget_picker_preview_trend_daily.xml"),
            listOf("Mon", "Tue", "Wed", "Thu", "Fri")
        )
    }

    private fun writePreview(source: File, output: File, trendDays: List<String>? = null) {
        val parser = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder()
        val document = parser.parse(source)
        val root = document.documentElement
        root.android("background", MATERIAL_BACKGROUND)
        root.android("theme", "@style/BreezyWeatherAndroidSWidget")
        val nodes = root.getElementsByTagName("*")
        var dayIndex = 0
        for (index in 0 until nodes.length) {
            val node = nodes.item(index) as Element
            if (node.getAttribute("style") == "@style/widget_background_card") {
                node.android("visibility", "gone")
            }

            if (node.tagName == "ImageView") {
                node.getAttributeNS(TOOLS_NS, "src").takeIf { it.isNotEmpty() }?.let { node.android("src", it) }
            }
            if (node.tagName != "TextView" && node.tagName != "TextClock") continue
            val textNode = if (node.tagName == "TextClock") {
                document.renameNode(node, null, "TextView") as Element
            } else {
                node
            }
            val previewText = textNode.getAttributeNS(TOOLS_NS, "text")
            if (previewText.isNotEmpty()) {
                textNode.android("text", previewText)
            }
            if (textNode.getAttributeNS(TOOLS_NS, "tag") == "trend_label") {
                trendDays?.let { textNode.android("text", it[dayIndex++]) }
            }
            if (textNode.getAttributeNS(ANDROID_NS, "id").endsWith("_alternate_calendar")) {
                textNode.android("visibility", "gone")
            }
            if (!textNode.hasAttributeNS(ANDROID_NS, "textColor")) {
                textNode.android("textColor", "?android:attr/textColorPrimary")
            }
        }
        TransformerFactory.newInstance().newTransformer().transform(DOMSource(document), StreamResult(output))
    }

    private fun Element.android(name: String, value: String) {
        setAttributeNS(ANDROID_NS, "android:$name", value)
    }
}
