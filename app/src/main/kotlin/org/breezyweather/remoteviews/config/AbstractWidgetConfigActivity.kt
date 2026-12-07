/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.remoteviews.config

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewConfiguration
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.RemoteViews
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.CallSuper
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatSpinner
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import breezyweather.domain.location.model.Location
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.common.extensions.doOnApplyWindowInsets
import org.breezyweather.common.extensions.dpToPx
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.common.extensions.getTabletListAdaptiveWidth
import org.breezyweather.common.extensions.hasPermission
import org.breezyweather.common.extensions.launchUI
import org.breezyweather.common.extensions.withIOContext
import org.breezyweather.common.options.appearance.CalendarHelper
import org.breezyweather.common.snackbar.Snackbar
import org.breezyweather.common.snackbar.SnackbarManager
import org.breezyweather.common.utils.helpers.SnackbarHelper
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.settings.ConfigStore
import org.breezyweather.remoteviews.common.WidgetAppearance
import org.breezyweather.remoteviews.common.WidgetLocations
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.common.WidgetSizeUtils
import org.breezyweather.remoteviews.common.WidgetUpdater
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.ratio.Ratio.Companion.percent
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Abstract widget config activity.
 */
abstract class AbstractWidgetConfigActivity : BreezyActivity() {
    protected var mTopContainer: FrameLayout? = null
    protected var mWallpaper: ImageView? = null
    protected var mWidgetContainer: FrameLayout? = null
    protected var mScrollView: NestedScrollView? = null
    protected var mCardStyleContainer: RelativeLayout? = null
    protected var mCardAlphaContainer: RelativeLayout? = null
    protected var mHideSubtitleContainer: RelativeLayout? = null
    protected var mHideSubtitleTitle: TextView? = null
    protected var mSubtitleDataContainer: RelativeLayout? = null
    protected var mTextColorContainer: RelativeLayout? = null
    protected var mClockFontContainer: RelativeLayout? = null
    protected var mHideAlternateCalendarContainer: RelativeLayout? = null
    protected var mAlignEndContainer: RelativeLayout? = null
    private var mBottomSheetBehavior: BottomSheetBehavior<*>? = null
    private var mBottomSheetScrollView: NestedScrollView? = null
    private var mSubtitleInputLayout: TextInputLayout? = null
    private var mSubtitleEditText: TextInputEditText? = null

    protected var destroyed = false
    protected var cardStyleValueNow: String? = null
    protected var cardStyles: Array<String> = emptyArray()
    protected var cardStyleValues: Array<String> = emptyArray()
    protected var cardAlpha = 0
    protected var hideSubtitle = false
    protected var subtitleDataValueNow: String? = null
    protected var subtitleData: Array<String> = emptyArray()
    protected var subtitleDataValues: Array<String> = emptyArray()
    protected var textColorValueNow: String? = null
    protected var textColors: Array<String> = emptyArray()
    protected var textColorValues: Array<String> = emptyArray()
    protected var clockFontValueNow: String? = null
    protected var clockFonts: Array<String> = emptyArray()
    protected var clockFontValues: Array<String> = emptyArray()
    protected var hideAlternateCalendar = false
    protected var alignEnd = false
    protected val appWidgetId: Int
        get() = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

    protected var widgetProvider: ComponentName? = null
        private set

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    private var availableLocations: List<Location> = emptyList()
    private var selectedLocations: List<String> = emptyList()
    private var locationPreviewJob: Job? = null
    protected var previewLocations: List<Location> = emptyList()
        private set

    protected var dailyTrend = false

    private var initialAppearance = WidgetAppearance()
    private val currentAppearance: WidgetAppearance
        get() = WidgetAppearance(
            cardStyleValueNow ?: WidgetAppearance.MATERIAL_YOU,
            cardAlpha,
            textColorValueNow ?: "light",
            dailyTrend
        )

    private var previewJob: Job? = null
    private var previewRequested = false

    private var mLastBackPressedTime: Long = -1

    // Workaround to properly resize layout and keep text input field visible when IME is open
    // For more information, see https://issuetracker.google.com/issues/36911528#comment100
    private class KeyboardResizeBugWorkaround private constructor(activity: Activity) {

        private val mChildOfContent: View
        private var usableHeightPrevious = 0
        private val frameLayoutParams: FrameLayout.LayoutParams

        init {
            val content = activity.findViewById<View>(android.R.id.content) as FrameLayout
            mChildOfContent = content.getChildAt(0)
            mChildOfContent.viewTreeObserver.addOnGlobalLayoutListener { possiblyResizeChildOfContent() }
            frameLayoutParams = mChildOfContent.layoutParams as FrameLayout.LayoutParams
        }

        private fun possiblyResizeChildOfContent() {
            val usableHeightNow = computeUsableHeight()
            if (usableHeightNow != usableHeightPrevious) {
                val usableHeightSansKeyboard = mChildOfContent.rootView.height
                val heightDifference = usableHeightSansKeyboard - usableHeightNow
                if (heightDifference > usableHeightSansKeyboard / 4) {
                    // keyboard probably just became visible
                    frameLayoutParams.height = usableHeightSansKeyboard - heightDifference
                } else {
                    // keyboard probably just became hidden
                    frameLayoutParams.height =
                        usableHeightSansKeyboard - getNavigationBarHeight(mChildOfContent.context)
                }
                mChildOfContent.requestLayout()
                usableHeightPrevious = usableHeightNow
            }
        }

        private fun computeUsableHeight(): Int {
            val r = Rect()
            mChildOfContent.getWindowVisibleDisplayFrame(r)
            return r.bottom
        }

        private fun getNavigationBarHeight(context: Context): Int {
            val hasMenuKey = ViewConfiguration.get(context).hasPermanentMenuKey()
            if (!hasMenuKey) {
                // This device has a navigation bar
                val resourceId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                return if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else 0
            }
            return 0
        }

        companion object {
            // To use this class, simply invoke assistActivity() on an Activity that already has its content view set.
            fun assistActivity(activity: Activity) {
                KeyboardResizeBugWorkaround(activity)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
            if (info?.configure?.className != javaClass.name || info.provider.packageName != packageName) {
                finish()
                return
            }
            widgetProvider = info.provider
        }
        setContentView(R.layout.activity_widget_config)
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
        lifecycleScope.launchUI {
            initializeLocationSelection()
            initData()
            readConfig()
            initView()
            updateAppearanceControls()
            updateHostView()
        }
        KeyboardResizeBugWorkaround.assistActivity(this)
    }

    private val onBackPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (
                (System.currentTimeMillis() - mLastBackPressedTime) <
                (Snackbar.ANIMATION_DURATION + Snackbar.ANIMATION_FADE_DURATION + SnackbarManager.LONG_DURATION_MS)
            ) {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            } else {
                mLastBackPressedTime = System.currentTimeMillis()
                SnackbarHelper.showSnackbar(getString(R.string.message_tap_again_to_exit))
            }
        }
    }

    override fun onCreateView(
        parent: View?,
        name: String,
        context: Context,
        attrs: AttributeSet,
    ): View? {
        return if (name == "ImageView") {
            ImageView(context, attrs)
        } else {
            super.onCreateView(parent, name, context, attrs)
        }
    }

    override fun onCreateView(
        name: String,
        context: Context,
        attrs: AttributeSet,
    ): View? {
        return if (name == "ImageView") {
            ImageView(context, attrs)
        } else {
            super.onCreateView(name, context, attrs)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        destroyed = true
    }

    @SuppressLint("MissingSuperCall")
    override fun onSaveInstanceState(outState: Bundle) {
        // do nothing.
    }

    @CallSuper
    open fun initData() {
        val res = resources
        cardStyleValueNow = "none"
        cardStyles = res.getStringArray(R.array.widget_card_styles)
        cardStyleValues = res.getStringArray(R.array.widget_card_style_values)
        cardAlpha = 100
        hideSubtitle = false
        subtitleDataValueNow = "time"
        val data = res.getStringArray(R.array.widget_subtitle_data)
        val dataValues = res.getStringArray(R.array.widget_subtitle_data_values)
        if (CalendarHelper.getAlternateCalendarSetting(this) != null) {
            subtitleData = arrayOf(data[0], data[1], data[2], data[3], data[4], data[5])
            subtitleDataValues = arrayOf(
                dataValues[0],
                dataValues[1],
                dataValues[2],
                dataValues[3],
                dataValues[4],
                dataValues[5]
            )
        } else {
            subtitleData = arrayOf(data[0], data[1], data[2], data[3], data[5])
            subtitleDataValues = arrayOf(dataValues[0], dataValues[1], dataValues[2], dataValues[3], dataValues[5])
        }
        textColorValueNow = "light"
        textColors = res.getStringArray(R.array.widget_text_colors)
        textColorValues = res.getStringArray(R.array.widget_text_color_values)
        clockFontValueNow = "light"
        clockFonts = res.getStringArray(R.array.widget_clock_fonts)
        clockFontValues = res.getStringArray(R.array.widget_clock_font_values)
        hideAlternateCalendar = false
        alignEnd = false
    }

    private fun readConfig() {
        configStoreName?.let { storeName ->
            val config = ConfigStore(this, storeName)
            cardStyleValueNow = config.getString(getString(R.string.key_card_style), cardStyleValueNow)
            cardAlpha = config.getInt(getString(R.string.key_card_alpha), cardAlpha)
            hideSubtitle = config.getBoolean(getString(R.string.key_hide_subtitle), hideSubtitle)
            subtitleDataValueNow = config.getString(getString(R.string.key_subtitle_data), subtitleDataValueNow)
            textColorValueNow = config.getString(getString(R.string.key_text_color), textColorValueNow)
            clockFontValueNow = config.getString(getString(R.string.key_clock_font), clockFontValueNow)
            hideAlternateCalendar = config.getBoolean(
                getString(R.string.key_hide_alternate_calendar),
                hideAlternateCalendar
            )
            alignEnd = config.getBoolean(getString(R.string.key_align_end), alignEnd)
        }
        widgetProvider?.let { provider ->
            val appearance = WidgetAppearance.read(this, provider, appWidgetId) ?: WidgetAppearance()
            cardStyleValueNow = appearance.background
            cardAlpha = appearance.opacity
            textColorValueNow = appearance.textColor
            dailyTrend = appearance.dailyTrend
        }
        initialAppearance = currentAppearance
    }

    @SuppressLint("UseSwitchCompatOrMaterialCode")
    @CallSuper
    open fun initView() {
        mWallpaper = findViewById(R.id.activity_widget_config_wall)
        bindWallpaper()
        mWidgetContainer = findViewById(R.id.activity_widget_config_widgetContainer)
        val screenWidth = resources.displayMetrics.widthPixels
        val adaptiveWidth = this.getTabletListAdaptiveWidth(screenWidth)
        val paddingHorizontal = (screenWidth - adaptiveWidth) / 2
        mTopContainer = findViewById<FrameLayout>(R.id.activity_widget_config_top).apply {
            val maxPreviewHeight = resources.configuration.screenHeightDp * 0.58f
            val previewHeight = (requestedPreviewSize.heightDp + 48f).coerceIn(128f, 328f)
            updateLayoutParams { height = dpToPx(minOf(previewHeight, maxPreviewHeight)).roundToInt() }
            mWidgetContainer!!.doOnApplyWindowInsets { view, insets ->
                val margin = resources.getDimensionPixelSize(R.dimen.small_margin)
                view.updatePadding(
                    top = insets.top + margin,
                    left = insets.left + paddingHorizontal + margin,
                    right = insets.right + paddingHorizontal + margin
                )
            }
        }
        mScrollView = findViewById<NestedScrollView>(R.id.activity_widget_config_scrollView).also {
            it.doOnApplyWindowInsets { view, insets ->
                view.updatePadding(
                    left = insets.left,
                    right = insets.right,
                    bottom = insets.bottom
                )
            }
        }

        mCardStyleContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_showCardContainer).apply {
            visibility = View.GONE
            bindDropdown(
                this,
                getString(R.string.widget_background),
                cardStyles.toList(),
                indexValue(cardStyleValues, cardStyleValueNow)
            ) { index ->
                if (cardStyleValueNow != cardStyleValues[index]) {
                    cardStyleValueNow = cardStyleValues[index]
                    updateAppearanceControls()
                    updateHostView()
                }
            }
        }

        mCardAlphaContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_cardAlphaContainer).apply {
            visibility = View.GONE
        }
        findViewById<Slider>(R.id.activity_widget_config_cardAlphaSlider).apply {
            valueFrom = 0f
            stepSize = 10f
            valueTo = 100f
            value = ((cardAlpha.toDouble() / 10.0).roundToInt() * 10.0).toFloat()
            setLabelFormatter { value: Float ->
                value.toDouble().percent.formatPercent(context, UnitWidth.NARROW)
            }
            addOnChangeListener { _, value, _ ->
                if (cardAlpha != value.roundToInt()) {
                    cardAlpha = value.roundToInt()
                    updateHostView()
                }
            }
        }

        mHideSubtitleTitle = findViewById<TextView>(R.id.activity_widget_config_hideSubtitleTitle).apply {
            text = getString(R.string.widget_label_hide_subtitle)
        }
        mHideSubtitleContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_hideSubtitleContainer).apply {
            visibility = View.GONE
        }
        findViewById<Switch>(R.id.activity_widget_config_hideSubtitleSwitch).apply {
            setOnCheckedChangeListener(HideSubtitleSwitchCheckListener())
            isChecked = hideSubtitle
        }

        mSubtitleDataContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_subtitleDataContainer).apply {
            visibility = View.GONE
        }
        findViewById<AppCompatSpinner>(R.id.activity_widget_config_subtitleDataSpinner).also {
            it.onItemSelectedListener = SubtitleDataSpinnerSelectedListener()
            it.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, subtitleData)
            it.setSelection(
                indexValue(subtitleDataValues, if (isCustomSubtitle) "custom" else subtitleDataValueNow),
                true
            )
        }

        mTextColorContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_blackTextContainer).apply {
            visibility = View.GONE
        }
        findViewById<AppCompatSpinner>(R.id.activity_widget_config_blackTextSpinner).also {
            it.onItemSelectedListener = TextColorSpinnerSelectedListener()
            it.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, textColors)
            it.setSelection(indexValue(textColorValues, textColorValueNow), true)
        }

        mClockFontContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_clockFontContainer).apply {
            visibility = View.GONE
        }
        findViewById<AppCompatSpinner>(R.id.activity_widget_config_clockFontSpinner).also {
            it.onItemSelectedListener = ClockFontSpinnerSelectedListener()
            it.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, clockFonts)
            it.setSelection(indexValue(clockFontValues, clockFontValueNow), true)
        }

        mHideAlternateCalendarContainer =
            findViewById<RelativeLayout>(R.id.activity_widget_config_hideAlternateCalendarContainer).apply {
                visibility = View.GONE
            }
        findViewById<Switch>(R.id.activity_widget_config_hideAlternateCalendarSwitch).apply {
            setOnCheckedChangeListener(HideAlternateCalendarSwitchCheckListener())
            isChecked = hideAlternateCalendar
        }

        mAlignEndContainer = findViewById<RelativeLayout>(R.id.activity_widget_config_alignEndContainer).apply {
            visibility = View.GONE
        }
        findViewById<Switch>(R.id.activity_widget_config_alignEndSwitch).apply {
            setOnCheckedChangeListener(AlignEndSwitchCheckListener())
            isChecked = alignEnd
        }

        val doneButton = findViewById<Button>(R.id.activity_widget_config_doneButton)
        widgetProvider?.let { bindLocationPicker(it, doneButton) }
        doneButton.setOnClickListener {
            doneButton.isEnabled = false
            val manager = AppWidgetManager.getInstance(this)
            val appearance = currentAppearance
            val provider = widgetProvider
            configStoreName?.let { storeName ->
                val editor = ConfigStore(this, storeName)
                    .edit()
                    .putBoolean(getString(R.string.key_hide_subtitle), hideSubtitle)
                    .putString(getString(R.string.key_subtitle_data), subtitleDataValueNow)
                    .putString(getString(R.string.key_clock_font), clockFontValueNow)
                    .putBoolean(getString(R.string.key_hide_alternate_calendar), hideAlternateCalendar)
                    .putBoolean(getString(R.string.key_align_end), alignEnd)
                if (provider == null && appearance != initialAppearance) {
                    editor
                        .putString(getString(R.string.key_card_style), appearance.background)
                        .putInt(getString(R.string.key_card_alpha), appearance.opacity)
                        .putString(getString(R.string.key_text_color), appearance.textColor)
                }
                editor.apply()
            }
            if (provider != null) {
                appearance.save(this, provider, appWidgetId)
                WidgetLocations.save(this, provider, appWidgetId, selectedLocations)
            } else if (appearance != initialAppearance) {
                manager.installedProviders
                    .filter { it.configure?.className == javaClass.name }
                    .forEach { info ->
                        manager.getAppWidgetIds(info.provider).forEach { appearance.save(this, info.provider, it) }
                    }
            }
            lifecycleScope.launchUI {
                try {
                    withIOContext {
                        widgetUpdater.update(if (provider == null) null else intArrayOf(appWidgetId))
                    }
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                    finish()
                } catch (error: RuntimeException) {
                    if (error is CancellationException) throw error
                    Log.e("WidgetConfig", "Unable to update the home-screen widget", error)
                    Toast.makeText(
                        this@AbstractWidgetConfigActivity,
                        R.string.widget_setup_error,
                        Toast.LENGTH_LONG
                    ).show()
                    doneButton.isEnabled = true
                }
            }
        }
        mBottomSheetScrollView = findViewById(R.id.activity_widget_config_custom_scrollView)
        mSubtitleInputLayout = findViewById(R.id.activity_widget_config_subtitle_inputLayout)
        mSubtitleInputLayout?.setEndIconOnClickListener {
            val message = getString(R.string.widget_custom_subtitle_explanation) + "\n\n" + subtitleCustomKeywords
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.widget_custom_subtitle_alert_box_title)
                .setMessage(message)
                .setPositiveButton(R.string.action_done, null)
                .show()
        }
        mSubtitleEditText = findViewById<TextInputEditText>(R.id.activity_widget_config_subtitle_inputter).apply {
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(charSequence: CharSequence, i: Int, i1: Int, i2: Int) {
                    // do nothing.
                }

                override fun onTextChanged(charSequence: CharSequence, i: Int, i1: Int, i2: Int) {
                    // do nothing.
                }

                override fun afterTextChanged(editable: Editable) {
                    subtitleDataValueNow = editable.toString()
                    updateHostView()
                }
            })
            setText(if (isCustomSubtitle) subtitleDataValueNow else "")
        }
        val scrollContainer = findViewById<LinearLayout>(R.id.activity_widget_config_scrollContainer)
        scrollContainer.post {
            scrollContainer.setPaddingRelative(0, 0, 0, mSubtitleInputLayout!!.measuredHeight)
        }
        val bottomSheet = findViewById<AppBarLayout>(R.id.activity_widget_config_custom_subtitle)
        mBottomSheetBehavior = BottomSheetBehavior.from(bottomSheet).apply {
            setState(BottomSheetBehavior.STATE_HIDDEN)
        }
        bottomSheet.post {
            mBottomSheetBehavior!!.peekHeight = mSubtitleInputLayout!!.measuredHeight
            setBottomSheetState(isCustomSubtitle)
        }
    }

    private suspend fun initializeLocationSelection() {
        availableLocations = withIOContext { widgetUpdater.savedLocations() }
        val provider = widgetProvider
        val multiCity = provider?.let(WidgetLocations::isMultiCity) ?: (this is MultiCityWidgetConfigActivity)
        val saved = provider?.let { WidgetLocations.read(this, it, appWidgetId) }
        val initial = saved ?: WidgetLocations.defaultSelection(
            availableLocations,
            multiCity,
            WidgetLocations.lastViewed(this)
        )
        selectedLocations = initial
        previewLocations = withIOContext { loadLocationPreview(initial) }
    }

    private suspend fun loadLocationPreview(ids: List<String>): List<Location> {
        val byId = availableLocations.associateBy(Location::formattedId)
        return ids.mapNotNull(byId::get).map { widgetUpdater.withWidgetWeather(it) }
    }

    protected fun bindDropdown(
        row: View,
        title: String,
        labels: List<String>,
        selection: Int,
        isSelectable: (Int) -> Boolean = { true },
        onSelected: (Int) -> Unit,
    ): AppCompatSpinner {
        val label = row.findViewById<TextView>(R.id.widget_config_dropdown_label)
        val spinner = row.findViewById<AppCompatSpinner>(R.id.widget_config_dropdown_spinner)
        spinner.id = View.generateViewId()
        label.text = title
        label.labelFor = spinner.id
        spinner.adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            labels
        ) {
            override fun areAllItemsEnabled() = labels.indices.all(isSelectable)

            override fun isEnabled(position: Int) = isSelectable(position)
        }
        spinner.setSelection(selection, false)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                if (position in labels.indices && isSelectable(position)) onSelected(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
        return spinner
    }

    private fun bindLocationPicker(provider: ComponentName, doneButton: Button) {
        val picker = findViewById<LinearLayout>(R.id.activity_widget_config_locations)
        picker.visibility = View.VISIBLE
        val ids = availableLocations.map(Location::formattedId)
        val names = availableLocations.map(::widgetLocationName)
        if (WidgetLocations.isMultiCity(provider)) {
            bindMultiCityPicker(picker, ids, names, doneButton)
            return
        }

        val selected = ids.indexOf(selectedLocations.firstOrNull())
        val labels = if (selected >= 0) {
            names
        } else {
            names + getString(
                if (selectedLocations.isEmpty()) R.string.widget_choose_location else R.string.widget_location_removed
            )
        }
        val row = layoutInflater.inflate(R.layout.widget_config_dropdown, picker, false)
        picker.addView(row)
        doneButton.isEnabled = selected >= 0
        bindDropdown(
            row,
            getString(R.string.settings_location),
            labels,
            selected.takeIf { it >= 0 } ?: names.size,
            isSelectable = { it in ids.indices }
        ) { position ->
            val locations = listOf(ids[position])
            if (locations != selectedLocations) updateSelectedLocations(locations, doneButton)
        }.isEnabled = ids.isNotEmpty()
    }

    private fun bindMultiCityPicker(
        picker: LinearLayout,
        ids: List<String>,
        names: List<String>,
        doneButton: Button,
    ) {
        val namesById = ids.zip(names).toMap()
        val controls = layoutInflater.inflate(R.layout.widget_config_multi_city, picker, false)
        picker.addView(controls)
        val button = controls.findViewById<Button>(R.id.widget_choose_cities)
        button.isEnabled = ids.isNotEmpty()
        val cityOrder = WidgetCityOrderAdapter(
            controls.findViewById<RecyclerView>(R.id.widget_city_order),
            labelFor = { id -> namesById[id] ?: getString(R.string.widget_location_removed) },
            onOrderChanged = { updateSelectedLocations(it, doneButton) }
        )
        cityOrder.submitLocations(selectedLocations)
        doneButton.isEnabled = selectedLocations.isNotEmpty() && selectedLocations.all { it in namesById }
        button.setOnClickListener {
            val checked = selectedLocations.filterTo(linkedSetOf()) { it in namesById }
            val checkedItems = BooleanArray(ids.size) { ids[it] in checked }
            val title = getString(R.string.widget_choose_up_to_locations, WidgetLocations.MAX_MULTI_CITY_LOCATIONS)
            MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMultiChoiceItems(names.toTypedArray(), checkedItems) {
                        dialog,
                        position,
                        selected,
                    ->
                    val pickerDialog = dialog as AlertDialog
                    if (!WidgetLocations.setCitySelected(checked, ids[position], selected)) {
                        checkedItems[position] = false
                        pickerDialog.listView.setItemChecked(position, false)
                    }
                    pickerDialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = checked.isNotEmpty()
                }
                .setPositiveButton(R.string.action_done) { _, _ ->
                    val locations = checked.toList()
                    cityOrder.submitLocations(locations)
                    updateSelectedLocations(locations, doneButton)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
                .getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = checked.isNotEmpty()
        }
    }

    private fun updateSelectedLocations(locations: List<String>, doneButton: Button) {
        selectedLocations = locations
        doneButton.isEnabled = locations.isNotEmpty() && locations.all { id ->
            availableLocations.any { it.formattedId == id }
        }
        locationPreviewJob?.cancel()
        locationPreviewJob = lifecycleScope.launchUI {
            previewLocations = withIOContext { loadLocationPreview(locations) }
            updateHostView()
        }
    }

    private fun widgetLocationName(location: Location): String =
        if (location.isCurrentPosition) getString(R.string.location_current) else location.getPlace(this)

    private fun updateAppearanceControls() {
        mCardAlphaContainer?.visibility =
            if (cardStyleValueNow == WidgetAppearance.MATERIAL_YOU ||
                cardStyleValueNow == WidgetAppearance.TRANSPARENT
            ) {
                View.GONE
            } else {
                View.VISIBLE
            }
        mTextColorContainer?.visibility =
            if (cardStyleValueNow == WidgetAppearance.TRANSPARENT) View.VISIBLE else View.GONE
    }

    protected abstract val defaultPreviewSize: WidgetSize

    private val launcherPreviewSize by lazy { WidgetSizeUtils.previewSize(this, appWidgetId) }
    private val requestedPreviewSize: WidgetSize
        get() = launcherPreviewSize ?: defaultPreviewSize

    fun updateHostView() {
        val container = mWidgetContainer ?: return
        if (previewRequested) return
        previewRequested = true
        container.doOnLayout {
            // Replacing children while the container is being laid out can leave the preview unmeasured.
            container.post {
                previewRequested = false
                if (isDestroyed || isFinishing) return@post
                val density = resources.displayMetrics.density
                val width = (container.width - container.paddingLeft - container.paddingRight) / density
                val height = (container.height - container.paddingTop - container.paddingBottom) / density
                if (width <= 0 || height <= 0) return@post
                val size =
                    WidgetSize(minOf(requestedPreviewSize.widthDp, width), minOf(requestedPreviewSize.heightDp, height))
                val render = previewRenderer(size, currentAppearance)
                previewJob?.cancel()
                previewJob = lifecycleScope.launchUI {
                    val view = try {
                        withIOContext { render() }.apply(applicationContext, container)
                    } catch (error: RuntimeException) {
                        if (error is CancellationException) throw error
                        Log.e("WidgetConfig", "Unable to render the widget preview", error)
                        layoutInflater.inflate(R.layout.widget_init, container, false)
                    }
                    container.removeAllViews()
                    container.addView(
                        view,
                        FrameLayout.LayoutParams(
                            dpToPx(size.widthDp).roundToInt(),
                            dpToPx(size.heightDp).roundToInt(),
                            Gravity.CENTER
                        )
                    )
                }
            }
        }
    }

    private fun setBottomSheetState(visible: Boolean) {
        if (visible) {
            mBottomSheetBehavior?.isHideable = false
            mBottomSheetBehavior?.setState(BottomSheetBehavior.STATE_COLLAPSED)
        } else {
            mBottomSheetBehavior?.isHideable = true
            mBottomSheetBehavior?.setState(BottomSheetBehavior.STATE_HIDDEN)
        }
    }

    internal abstract fun previewRenderer(size: WidgetSize, appearance: WidgetAppearance): () -> RemoteViews
    abstract val configStoreName: String?
    private fun indexValue(values: Array<String>, current: String?): Int {
        for (i in values.indices) {
            if (values[i] == current) {
                return i
            }
        }
        return 0
    }

    private val isCustomSubtitle: Boolean
        get() {
            for (v in subtitleDataValues) {
                if (v != "custom" && v == subtitleDataValueNow) {
                    return false
                }
            }
            return true
        }

    @Suppress("ktlint")
    private val subtitleCustomKeywords: String
        get() = """
            ${getString(R.string.widget_custom_subtitle_keyword_cw)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cw_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_ct)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_ct_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_ctd)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_ctd_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_at)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_at_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_atd)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_atd_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_cwd)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cwd_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_caqi)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_caqi_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_cuv)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cuv_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_ch)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_ch_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_cdp)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cdp_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_cps)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cps_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_cv)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_cv_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_al)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_al_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_als)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_als_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_l)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_l_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_lat)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_lat_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_lon)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_lon_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_ut)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_ut_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_d)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_d_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_lc)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_lc_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_w)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_w_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_ws)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_ws_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_dd)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_dd_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_hd)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_hd_description)}
            ${getString(R.string.widget_custom_subtitle_keyword_enter)}${getString(R.string.colon_separator)}${getString(R.string.widget_custom_subtitle_keyword_enter_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xdw)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xdw_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xnw)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xnw_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xdt)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xdt_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xnt)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xnt_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xdtd)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xdtd_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xntd)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xntd_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xdp)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xdp_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xnp)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xnp_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xdwd)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xdwd_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xnwd)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xnwd_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xaqi)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xaqi_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xpis)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xpis_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xsr)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xsr_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xss)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xss_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xmr)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xmr_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xms)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xms_description)}

            ${getString(R.string.widget_custom_subtitle_keyword_xmp)}${getString(R.string.colon_separator)}
            ${getString(R.string.widget_custom_subtitle_keyword_xmp_description)}
            """.trimIndent()
    protected val isHideAlternateCalendarContainerVisible: Int
        get() = if (CalendarHelper.getAlternateCalendarSetting(this) != null) {
            View.VISIBLE
        } else {
            View.GONE
        }

    @SuppressLint("MissingPermission")
    private fun bindWallpaper() {
        lifecycleScope.launchUI {
            val wallpaper = withIOContext {
                try {
                    WallpaperManager.getInstance(applicationContext).drawable
                } catch (_: RuntimeException) {
                    null
                }
            }
            if (wallpaper != null) mWallpaper?.setImageDrawable(wallpaper)
        }
    }

    /**
     * @return true : already got permissions.
     * false: request permissions.
     */
    private fun checkPermissions(requestCode: Int): Boolean {
        if (!hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), requestCode)
            return false
        }
        return true
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            1 -> {
                bindWallpaper()
                updateHostView()
            }
        }
    }

    // on check changed listener(switch).
    private inner class HideSubtitleSwitchCheckListener : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
            hideSubtitle = isChecked
            updateHostView()
        }
    }

    private inner class HideAlternateCalendarSwitchCheckListener : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
            hideAlternateCalendar = isChecked
            updateHostView()
        }
    }

    private inner class AlignEndSwitchCheckListener : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
            alignEnd = isChecked
            updateHostView()
        }
    }

    // on item selected listener.
    private inner class SubtitleDataSpinnerSelectedListener : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(adapterView: AdapterView<*>?, view: View, i: Int, l: Long) {
            setBottomSheetState(subtitleDataValues[i] == "custom")
            if (subtitleDataValueNow != subtitleDataValues[i]) {
                subtitleDataValueNow = if (subtitleDataValues[i] == "custom") {
                    val editable = mSubtitleEditText!!.text
                    editable?.toString() ?: ""
                } else {
                    subtitleDataValues[i]
                }
                updateHostView()
            }
        }

        override fun onNothingSelected(adapterView: AdapterView<*>?) {
            // do nothing.
        }
    }

    private inner class TextColorSpinnerSelectedListener : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(adapterView: AdapterView<*>?, view: View, i: Int, l: Long) {
            if (textColorValueNow != textColorValues[i]) {
                textColorValueNow = textColorValues[i]
                if (textColorValueNow != "auto") {
                    updateHostView()
                    return
                }
                val hasPermission = checkPermissions(1)
                if (hasPermission) {
                    updateHostView()
                }
            }
        }

        override fun onNothingSelected(adapterView: AdapterView<*>?) {
            // do nothing.
        }
    }

    private inner class ClockFontSpinnerSelectedListener : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(adapterView: AdapterView<*>?, view: View, i: Int, l: Long) {
            if (clockFontValueNow != clockFontValues[i]) {
                clockFontValueNow = clockFontValues[i]
                updateHostView()
            }
        }

        override fun onNothingSelected(adapterView: AdapterView<*>?) {
            // do nothing.
        }
    }
}
