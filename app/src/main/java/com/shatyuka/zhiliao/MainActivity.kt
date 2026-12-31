package com.shatyuka.zhiliao

import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.pixelbrook.zhiliao.Launcher
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

class MainActivity : ComponentActivity() {
    private lateinit var preferences: SharedPreferences

    private var launcherEnabled by mutableStateOf(true)
    private var hookValues by mutableStateOf<Map<String, Boolean>>(emptyMap())
    private var textValues by mutableStateOf<Map<String, String>>(emptyMap())
    private var showCompatibilityDialog by mutableStateOf(false)
    private var pendingConfirmOption by mutableStateOf<HookOption?>(null)
    private val scopeRefresh = Runnable { ModulePreferences.refreshScope() }
    private val onPreferencesBound: (SharedPreferences) -> Unit = { remote ->
        runOnUiThread {
            if (!isDestroyed) {
                preferences = remote
                reloadHookValues()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE)
        CompatibilityRegistry.initialize(resources, -1, "")
        enableEdgeToEdge()
        launcherEnabled = isLauncherEnabled()
        reloadHookValues()
        ModulePreferences.connect(this, onPreferencesBound)
        setContent { ZhiliaoApp() }
    }

    override fun onDestroy() {
        ModulePreferences.disconnect(onPreferencesBound)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        ModulePreferences.refreshScope()
        window.decorView.removeCallbacks(scopeRefresh)
        window.decorView.postDelayed(scopeRefresh, SCOPE_RECHECK_DELAY_MS)
    }

    override fun onPause() {
        window.decorView.removeCallbacks(scopeRefresh)
        super.onPause()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ZhiliaoApp() {
        val background = colorResource(R.color.module_background)
        val surface = colorResource(R.color.module_surface)
        val primary = colorResource(R.color.module_primary)
        val onSurface = colorResource(R.color.module_on_surface)
        val onSurfaceVariant = colorResource(R.color.module_on_surface_variant)
        val scheme = if (isSystemInDarkTheme()) {
            darkColorScheme(
                primary = primary,
                background = background,
                surface = surface,
                onSurface = onSurface,
                onSurfaceVariant = onSurfaceVariant,
            )
        } else {
            lightColorScheme(
                primary = primary,
                background = background,
                surface = surface,
                onSurface = onSurface,
                onSurfaceVariant = onSurfaceVariant,
            )
        }
        MaterialTheme(colorScheme = scheme) {
            Scaffold(
                containerColor = background,
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.SemiBold) },
                        actions = {
                            IconButton(onClick = { openUrl(GITHUB_URL) }) {
                                Icon(
                                    painterResource(R.drawable.ic_github),
                                    contentDescription = stringResource(R.string.github_homepage),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
                    )
                },
            ) { insets ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(insets),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item { HeroCard() }
                    item { SectionTitle(stringResource(R.string.module_settings)) }
                    item { MasterSettingsCard() }
                    HOOK_GROUPS.forEach { group ->
                        item(group.title) { SectionTitle(stringResource(group.title)) }
                        item("hooks-${group.title}") { HookSettingsCard(group.options) }
                    }
                    item { SectionTitle(stringResource(R.string.custom_filter)) }
                    item { CustomFilterCard() }
                    item { SectionTitle(stringResource(R.string.webview_settings)) }
                    item { WebViewSettingsCard() }
                    item { SectionTitle(stringResource(R.string.cleanup_settings)) }
                    item { CleanupSettingsCard() }
                    item { SectionTitle(stringResource(R.string.debug_settings)) }
                    item { HookSettingsCard(DEBUG_OPTIONS) }
                    item {
                        SettingsCard {
                            SettingSwitch(
                                title = stringResource(R.string.show_launcher_icon),
                                summary = stringResource(R.string.show_launcher_icon_summary),
                                checked = launcherEnabled,
                            ) {
                                launcherEnabled = it
                                applyLauncherVisibility(it)
                            }
                        }
                    }
                    item { SectionTitle(stringResource(R.string.about)) }
                    item { AboutCard() }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }

            if (showCompatibilityDialog) CompatibilityDialog()
            pendingConfirmOption?.let { option ->
                AlertDialog(
                    onDismissRequest = { pendingConfirmOption = null },
                    title = { Text(stringResource(option.confirmTitle)) },
                    text = {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 460.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(stringResource(option.confirmMessage))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            pendingConfirmOption = null
                            setHookValue(option.key, true)
                        }) {
                            Text(stringResource(R.string.agree_and_enable))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingConfirmOption = null }) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    },
                )
            }
        }
    }

    @Composable
    private fun MasterSettingsCard() {
        val master = hookValues[KEY_MASTER] ?: false
        SettingsCard {
            SettingSwitch(
                title = stringResource(R.string.enable_module),
                summary = stringResource(R.string.enable_module_summary),
                checked = master,
            ) { setHookValue(KEY_MASTER, it) }
        }
    }

    @Composable
    private fun HookSettingsCard(options: List<HookOption>) {
        val master = hookValues[KEY_MASTER] ?: false
        SettingsCard {
            options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider()
                SettingSwitch(
                    title = stringResource(option.title),
                    summary = stringResource(option.summary),
                    checked = hookValues[option.key] ?: option.default,
                    enabled = master,
                ) { enabled ->
                    if (enabled && option.confirmTitle != 0 && option.confirmMessage != 0) {
                        pendingConfirmOption = option
                    } else {
                        setHookValue(option.key, enabled)
                    }
                }
            }
        }
    }

    @Composable
    private fun CustomFilterCard() {
        val master = hookValues[KEY_MASTER] ?: false
        SettingsCard {
            REGEX_OPTIONS.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider()
                SettingTextField(option, master, validateRegex = true)
            }
        }
    }

    @Composable
    private fun WebViewSettingsCard() {
        val master = hookValues[KEY_MASTER] ?: false
        SettingsCard {
            WEBVIEW_OPTIONS.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider()
                HookSetting(option, master)
            }
            HorizontalDivider()
            SettingTextField(JS_OPTION, master, multiline = true)
        }
    }

    @Composable
    private fun CleanupSettingsCard() {
        val master = hookValues[KEY_MASTER] ?: false
        SettingsCard {
            CLEANUP_OPTIONS.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider()
                HookSetting(option, master)
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(stringResource(R.string.clean_once), fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(R.string.clean_once_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = ::requestOneTimeClean, enabled = master) {
                    Text(stringResource(R.string.request_clean))
                }
            }
        }
    }

    @Composable
    private fun HeroCard() {
        Card(
            colors = CardDefaults.cardColors(containerColor = colorResource(R.color.module_hero)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_cicada_outline),
                    contentDescription = null,
                    tint = colorResource(R.color.module_primary),
                    modifier = Modifier.size(48.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(R.string.version_format, currentVersionName()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    @Composable
    private fun SectionTitle(title: String) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
    }

    @Composable
    private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) { Column(content = content) }
    }

    @Composable
    private fun SettingSwitch(
        title: String,
        summary: String,
        checked: Boolean,
        enabled: Boolean = true,
        onChecked: (Boolean) -> Unit,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, enabled = enabled, onCheckedChange = onChecked)
        }
    }

    @Composable
    private fun HookSetting(option: HookOption, master: Boolean) {
        SettingSwitch(
            title = stringResource(option.title),
            summary = stringResource(option.summary),
            checked = hookValues[option.key] ?: option.default,
            enabled = master,
        ) { setHookValue(option.key, it) }
    }

    @Composable
    private fun SettingTextField(
        option: TextOption,
        enabled: Boolean,
        validateRegex: Boolean = false,
        multiline: Boolean = false,
    ) {
        val value = textValues[option.key].orEmpty()
        val invalidRegex = validateRegex && !isValidRegex(value)
        OutlinedTextField(
            value = value,
            onValueChange = { setTextValue(option.key, it) },
            enabled = enabled,
            label = { Text(stringResource(option.title)) },
            supportingText = {
                Text(
                    if (invalidRegex) stringResource(R.string.invalid_regex)
                    else stringResource(option.summary),
                )
            },
            isError = invalidRegex,
            singleLine = !multiline,
            minLines = if (multiline) 3 else 1,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }

    private fun reloadHookValues() {
        hookValues = buildMap {
            put(KEY_MASTER, preferences.getBoolean(KEY_MASTER, false))
            HOOK_OPTIONS.forEach { put(it.key, preferences.getBoolean(it.key, it.default)) }
        }
        textValues = TEXT_OPTIONS.associate { option ->
            option.key to preferences.getString(option.key, "").orEmpty()
        }
    }

    private fun setHookValue(key: String, value: Boolean) {
        preferences.edit { putBoolean(key, value) }
        hookValues = hookValues + (key to value)
    }

    private fun setTextValue(key: String, value: String) {
        preferences.edit { putString(key, value) }
        textValues = textValues + (key to value)
    }

    private fun requestOneTimeClean() {
        val saved = runCatching { CleanupRequest.submit(preferences) }.getOrDefault(false)
        val message = if (saved) R.string.clean_requested else R.string.clean_request_failed
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun isValidRegex(value: String): Boolean {
        if (value.isEmpty()) return true
        return try {
            Pattern.compile(value)
            true
        } catch (_: PatternSyntaxException) {
            false
        }
    }

    @Composable
    private fun AboutCard() {
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openUrl(GITHUB_URL) }
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_github), contentDescription = null, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(stringResource(R.string.github_homepage), fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.open_source_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.open_link),
                    modifier = Modifier.size(24.dp),
                )
            }
            HorizontalDivider()
            Text(
                stringResource(R.string.module_credits),
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCompatibilityDialog = true }
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_cicada_outline),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    stringResource(R.string.view_compatible_versions),
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }

    @Composable
    private fun CompatibilityDialog() {
        AlertDialog(
            onDismissRequest = { showCompatibilityDialog = false },
            icon = { Icon(painterResource(R.drawable.ic_cicada_outline), contentDescription = null) },
            title = { Text(stringResource(R.string.compatibility_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CompatibilityRegistry.getAdaptedVersions().groupBy { it.displayName }.forEach { (displayName, entries) ->
                        val versions = entries.distinctBy { it.versionName to it.minVersionCode }
                            .joinToString("、") { entry ->
                                val codes = if (entry.minVersionCode == entry.maxVersionCode) {
                                    entry.minVersionCode.toString()
                                } else {
                                    "${entry.minVersionCode}–${entry.maxVersionCode}"
                                }
                                "${entry.versionName}（$codes）"
                            }
                        Text("$displayName：$versions")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompatibilityDialog = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    private fun isLauncherEnabled(): Boolean =
        packageManager.getComponentEnabledSetting(launcherComponent()) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    private fun applyLauncherVisibility(enabled: Boolean) {
        packageManager.setComponentEnabledSetting(
            launcherComponent(),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        Toast.makeText(this, if (enabled) R.string.launcher_shown else R.string.launcher_hidden, Toast.LENGTH_SHORT).show()
    }

    private fun launcherComponent() = ComponentName(this, Launcher::class.java)

    private fun currentVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: getString(R.string.unknown)
    }.getOrDefault(getString(R.string.unknown))

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val SCOPE_RECHECK_DELAY_MS = 750L
        private data class HookOption(
            val key: String,
            val title: Int,
            val summary: Int,
            val default: Boolean = false,
            val confirmTitle: Int = 0,
            val confirmMessage: Int = 0,
        )

        private data class HookGroup(
            val title: Int,
            val options: List<HookOption>,
        )

        private data class TextOption(
            val key: String,
            val title: Int,
            val summary: Int,
        )

        private const val PREFS = "module_settings"
        private const val KEY_MASTER = "switch_mainswitch"
        private const val GITHUB_URL = "https://github.com/pixelbrook-lab/Zhiliao"

        private val AD_OPTIONS = listOf(
            HookOption("switch_launchad", R.string.remove_launch_ads, R.string.remove_launch_ads_summary, true),
            HookOption("switch_feedad", R.string.remove_feed_ads, R.string.remove_feed_ads_summary, true),
            HookOption("switch_answerlistad", R.string.remove_answer_list_ads, R.string.remove_answer_list_ads_summary, true),
            HookOption("switch_commentad", R.string.remove_comment_ads, R.string.remove_comment_ads_summary, true),
            HookOption("switch_sharead", R.string.remove_share_ads, R.string.remove_share_ads_summary, true),
            HookOption("switch_answerad", R.string.remove_answer_ads, R.string.remove_answer_ads_summary, true),
            HookOption("switch_searchad", R.string.remove_search_ads, R.string.remove_search_ads_summary, true),
            HookOption("switch_cashentry", R.string.hide_cash_entry, R.string.hide_cash_entry_summary, true),
        )

        private val CONTENT_OPTIONS = listOf(
            HookOption("switch_video", R.string.filter_video, R.string.filter_video_summary),
            HookOption("switch_removearticle", R.string.filter_article, R.string.filter_article_summary),
            HookOption("switch_pin", R.string.filter_pin, R.string.filter_pin_summary),
            HookOption("switch_marketcard", R.string.remove_market_card, R.string.remove_market_card_summary),
            HookOption("switch_club", R.string.remove_answer_club, R.string.remove_answer_club_summary),
            HookOption("switch_goods", R.string.remove_goods, R.string.remove_goods_summary),
            HookOption("switch_related", R.string.remove_related_search, R.string.remove_related_search_summary),
            HookOption("switch_searchwords", R.string.remove_search_words, R.string.remove_search_words_summary),
            HookOption("switch_externlink", R.string.open_external_links_in_app, R.string.open_external_links_in_app_summary),
            HookOption("switch_externlinkex", R.string.open_external_links, R.string.open_external_links_summary),
            HookOption("switch_colormode", R.string.prevent_color_mode, R.string.prevent_color_mode_summary),
            HookOption("switch_tag", R.string.show_card_type, R.string.show_card_type_summary),
            HookOption("switch_statusbar", R.string.immersive_status_bar, R.string.immersive_status_bar_summary),
            HookOption("switch_fullscreen", R.string.prevent_fullscreen, R.string.prevent_fullscreen_summary),
            HookOption("switch_thirdpartylogin", R.string.unlock_third_party_login, R.string.unlock_third_party_login_summary),
            HookOption("switch_autorefresh", R.string.prevent_auto_refresh, R.string.prevent_auto_refresh_summary),
        )

        private val CUSTOM_OPTIONS = listOf(
            HookOption("switch_nextanswer", R.string.hide_next_answer, R.string.hide_next_answer_summary, true),
            HookOption("switch_follow_discover_friend", R.string.hide_follow_discover_friend, R.string.hide_follow_discover_friend_summary, true),
            HookOption("switch_top_activity_tab", R.string.hide_top_activity_tab, R.string.hide_top_activity_tab_summary, true),
            HookOption("switch_top_audio", R.string.hide_top_audio, R.string.hide_top_audio_summary, true),
            HookOption("switch_feed_focus_banner", R.string.hide_feed_focus_banner, R.string.hide_feed_focus_banner_summary, true),
            HookOption("switch_feed_float_tip", R.string.hide_feed_float_tip, R.string.hide_feed_float_tip_summary, true),
            HookOption("switch_feed_close_btn", R.string.hide_feed_close_btn, R.string.hide_feed_close_btn_summary, true),
            HookOption("switch_hot_discussion_pill", R.string.hide_hot_discussion_pill, R.string.hide_hot_discussion_pill_summary, true),
            HookOption("switch_hot_top_clutter", R.string.hide_hot_top_clutter, R.string.hide_hot_top_clutter_summary, true),
            HookOption("switch_hot_vote_card", R.string.hide_hot_vote_card, R.string.hide_hot_vote_card_summary, true),
            HookOption("switch_mine_promo_widgets", R.string.hide_mine_promo_widgets, R.string.hide_mine_promo_widgets_summary, true),
            HookOption("switch_comment_atmosphere", R.string.hide_comment_atmosphere, R.string.hide_comment_atmosphere_summary, true),
            HookOption("switch_search_ai", R.string.hide_search_ai, R.string.hide_search_ai_summary, true),
            HookOption("switch_search_voice", R.string.hide_search_voice, R.string.hide_search_voice_summary, true),
            HookOption("switch_search_pendant", R.string.hide_search_pendant, R.string.hide_search_pendant_summary, true),
            HookOption("switch_block_app_update", R.string.block_app_update, R.string.block_app_update_summary, true),
            HookOption("switch_push_guide_dialog", R.string.hide_push_guide_dialog, R.string.hide_push_guide_dialog_summary, true),
            HookOption(
                "switch_zhiplus_softad",
                R.string.hide_zhiplus_softad,
                R.string.hide_zhiplus_softad_summary,
                default = false,
                confirmTitle = R.string.zhiplus_softad_confirm_title,
                confirmMessage = R.string.zhiplus_softad_confirm_message,
            ),
        )

        private val UI_OPTIONS = listOf(
            HookOption("switch_livebutton", R.string.hide_live_button, R.string.hide_live_button_summary),
            HookOption("switch_reddot", R.string.hide_red_dots, R.string.hide_red_dots_summary),
            HookOption("switch_vipbanner", R.string.hide_vip_banner, R.string.hide_vip_banner_summary),
            HookOption("switch_hotbanner", R.string.hide_hot_banner, R.string.hide_hot_banner_summary),
            HookOption("switch_article", R.string.simplify_article_page, R.string.simplify_article_page_summary),
            HookOption("switch_feedtophot", R.string.hide_feed_top_hot, R.string.hide_feed_top_hot_summary),
            HookOption("switch_minehybrid", R.string.hide_mine_cards, R.string.hide_mine_cards_summary),
            HookOption("switch_subscribe", R.string.hide_follow_button, R.string.hide_follow_button_summary),
        )

        private val NAVIGATION_OPTIONS = listOf(
            HookOption("switch_vipnav", R.string.hide_vip_nav, R.string.hide_nav_summary),
            HookOption("switch_videonav", R.string.hide_video_nav, R.string.hide_nav_summary),
            HookOption("switch_friendnav", R.string.hide_follow_nav, R.string.hide_nav_summary),
            HookOption("switch_panelnav", R.string.hide_publish_nav, R.string.hide_nav_summary),
            HookOption("switch_findnav", R.string.hide_discover_nav, R.string.hide_nav_summary),
            HookOption("switch_navres", R.string.disable_nav_theme, R.string.disable_nav_theme_summary),
            HookOption("switch_nipple", R.string.flatten_bottom_nav, R.string.flatten_bottom_nav_summary),
        )

        private val WEBVIEW_OPTIONS = listOf(
            HookOption("switch_watermark", R.string.remove_web_watermark, R.string.remove_web_watermark_summary),
            HookOption("switch_webview_debug", R.string.enable_webview_debug, R.string.enable_webview_debug_summary),
        )

        private val CLEANUP_OPTIONS = listOf(
            HookOption("switch_autoclean", R.string.auto_clean, R.string.auto_clean_summary),
            HookOption("switch_silenceclean", R.string.silent_clean, R.string.silent_clean_summary),
        )

        private val DEBUG_OPTIONS = listOf(
            HookOption("switch_hidetoast", R.string.hide_failure_toast, R.string.hide_failure_toast_summary),
        )

        private val HOOK_GROUPS = listOf(
            HookGroup(R.string.custom_settings, CUSTOM_OPTIONS),
            HookGroup(R.string.ad_settings, AD_OPTIONS),
            HookGroup(R.string.content_settings, CONTENT_OPTIONS),
            HookGroup(R.string.interface_settings, UI_OPTIONS),
            HookGroup(R.string.navigation_settings, NAVIGATION_OPTIONS),
        )

        private val REGEX_OPTIONS = listOf(
            TextOption("edit_title", R.string.filter_title_regex, R.string.regex_filter_summary),
            TextOption("edit_author", R.string.filter_author_regex, R.string.regex_filter_summary),
            TextOption("edit_content", R.string.filter_content_regex, R.string.regex_filter_summary),
        )

        private val JS_OPTION = TextOption("edit_js", R.string.custom_javascript, R.string.custom_javascript_summary)
        private val TEXT_OPTIONS = REGEX_OPTIONS + JS_OPTION
        private val HOOK_OPTIONS = HOOK_GROUPS.flatMap { it.options } +
            WEBVIEW_OPTIONS + CLEANUP_OPTIONS + DEBUG_OPTIONS
    }
}
