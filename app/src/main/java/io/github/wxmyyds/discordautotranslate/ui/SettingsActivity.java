package io.github.wxmyyds.discordautotranslate.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Switch;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import io.github.wxmyyds.discordautotranslate.R;
import io.github.wxmyyds.discordautotranslate.core.Config;
import io.github.wxmyyds.discordautotranslate.core.CookieStore;
import io.github.wxmyyds.discordautotranslate.core.TranslationScope;
import io.github.wxmyyds.discordautotranslate.core.ConfigurationSync;
import io.github.wxmyyds.discordautotranslate.core.Protocols;
import io.github.wxmyyds.discordautotranslate.core.MemoryPrefs;
import io.github.wxmyyds.discordautotranslate.core.PreferenceCommit;
import io.github.wxmyyds.discordautotranslate.core.ProjectLog;
import io.github.wxmyyds.discordautotranslate.core.TranslationException;
import io.github.wxmyyds.discordautotranslate.translate.ApiTester;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

import io.github.libxposed.service.XposedService;

/** 设置界面（需求 §5.7）。 */
public class SettingsActivity extends Activity implements XposedServiceConnectionHolder.Listener {

    private static final String LOCAL_PREFS_NAME = "settings_before_activation";
    private static final String STATE_DRAFT = "configuration_draft";

    private static final String[] TARGET_LANGUAGE_VALUES = {
            "简体中文", "繁體中文", "English", "日本語", "한국어", "Русский",
            "Українська", "Español", "Français", "Deutsch", "Português", "Italiano",
            "العربية", "فارسی", "हिन्दी", "বাংলা", "ไทย", "עברית", "Ελληνικά",
            "Tiếng Việt", "Türkçe", "Bahasa Indonesia"
    };
    private static final String[] TARGET_LANGUAGE_LABELS_EN = {
            "Simplified Chinese", "Traditional Chinese", "English", "Japanese", "Korean",
            "Russian", "Ukrainian", "Spanish", "French", "German", "Portuguese", "Italian",
            "Arabic", "Persian", "Hindi", "Bengali", "Thai", "Hebrew", "Greek",
            "Vietnamese", "Turkish", "Indonesian"
    };
    private static final String[] TARGET_LANGUAGE_LABELS_ZH = {
            "简体中文", "繁體中文", "英语", "日语", "韩语", "俄语", "乌克兰语", "西班牙语",
            "法语", "德语", "葡萄牙语", "意大利语", "阿拉伯语", "波斯语", "印地语",
            "孟加拉语", "泰语", "希伯来语", "希腊语", "越南语", "土耳其语", "印尼语"
    };

    private static final String[] MODEL_PROTOCOLS = {
            Config.PROTOCOL_OPENAI_RESPONSES,
            Config.PROTOCOL_OPENAI_COMPATIBLE,
            Config.PROTOCOL_ANTHROPIC_MESSAGES
    };
    private static final String[] MODEL_LABELS = {
            "OpenAI-Responses", "OpenAI-Compatible", "Anthropic-Messages"
    };
    private static final String[] TRADITIONAL_PROTOCOLS = {
            Config.PROTOCOL_GOOGLE_WEB,
            Config.PROTOCOL_GOOGLE_API
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService testExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor();
    private final SettingsPersistence persistence =
            new SettingsPersistence(saveExecutor, action -> mainHandler.post(action));

    @Nullable
    private XposedService service;
    private SharedPreferences prefs;
    @Nullable
    private SharedPreferences remotePrefs;
    @Nullable
    private Future<?> testFuture;
    @Nullable
    private ApiTester.Call testCall;

    private long testGeneration;
    private volatile long serviceGeneration;
    private long subscribedConnectionGeneration = -1;
    private long formGeneration;
    private long syncAttemptGeneration = -1;
    private long syncJobGeneration;
    private boolean saveInProgress;
    private boolean syncInProgress;
    private boolean started;
    private volatile boolean destroyed;
    private boolean configurationLoaded;

    private RadioGroup serviceGroupRadio;
    private RadioButton modelGroupRadio;
    private RadioButton traditionalGroupRadio;
    private Spinner serviceSpinner;
    private ArrayAdapter<String> modelAdapter;
    private ArrayAdapter<String> traditionalAdapter;
    @Nullable
    private String selectedProtocol = Config.DEF_PROTOCOL;
    private String lastModelProtocol = Config.DEF_PROTOCOL;
    private String lastTraditionalProtocol = Config.PROTOCOL_GOOGLE_WEB;
    private String modelApiKeyDraft = "";
    private String googleApiKeyDraft = "";
    private TextView serviceHintView;
    private View serviceListContainer;
    private View streamingSection;
    private View urlSection;
    private View keySection;
    private View modelSection;
    private View headersSection;
    private View systemPromptSection;
    private Spinner targetLanguageSpinner;
    private ArrayAdapter<String> targetLanguageAdapter;
    private final List<String> targetLanguageValues = new ArrayList<>();
    private boolean chineseUi;
    private boolean loadingUi;
    private boolean hasUnsavedChanges;
    private boolean persistedConfigInvalid;
    private CharSequence[] fieldHints;
    @Nullable
    private String baselineProtocol;
    @Nullable
    private String baselineTargetLanguage;
    private EditText urlInput;
    private EditText keyInput;
    private EditText modelInput;
    private EditText headersInput;
    private EditText systemPromptInput;
    private EditText timeoutInput;
    private EditText concurrencyInput;
    private Switch enabledInput;
    private Switch loggingInput;
    private Switch streamingInput;
    private TextView enabledHint;
    private TextView loggingHint;
    private TextView streamingHint;
    private TextView statusText;
    private TextView resultText;
    private EditText testTextInput;
    private Button saveButton;
    private Button resetButton;
    private Button configCheckButton;
    private Button testConnectionButton;
    private Button testTranslationButton;
    private Button scopeButton;
    private TextView scopeSummary;
    private TranslationScope scopeDraft = TranslationScope.ALL;
    private Dialog scopeDialog;
    private Bundle pendingScopeEditor;
    private static final String STATE_SCOPE_EDITOR = "scope_editor";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        chineseUi = isChineseSystemLanguage();
        setTitle(R.string.module_name);
        setContentView(buildContentView());
        CookieStore.shared().attachFile(new java.io.File(getFilesDir(), "dat_cookies.json"));
        prefs = getSharedPreferences(LOCAL_PREFS_NAME, MODE_PRIVATE);
        installDirtyTracking();
        restoreDraft(savedInstanceState);
        pendingScopeEditor = savedInstanceState == null ? null : savedInstanceState.getBundle(STATE_SCOPE_EDITOR);
        loadIntoUi();
        updateSaveButtonState();
        if (!persistedConfigInvalid) {
            updateStatus(getString(R.string.status_local_ready));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (configurationLoaded && !saveInProgress && !syncInProgress && !hasUnsavedChanges) {
            loadIntoUi();
        }
        if (service != null && (XposedServiceConnectionHolder.currentService() == null
                || subscribedConnectionGeneration
                        != XposedServiceConnectionHolder.connectionGeneration())) {
            onServiceDied(service);
        }
        XposedServiceConnectionHolder.bind(this);
        persistence.start();
        if (pendingScopeEditor != null && configurationLoaded && !persistence.isLoading()) openScopeEditor();
        updateSaveButtonState();
    }

    @Override
    protected void onStop() {
        started = false;
        persistence.stop();
        if (scopeDialog != null) {
            pendingScopeEditor = TranslationScopeEditor.saveState(scopeDialog);
            scopeDialog.dismiss(); scopeDialog = null;
        }
        XposedServiceConnectionHolder.unbind(this);
        cancelPendingTest();
        updateSaveButtonState();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        persistence.destroy();
        mainHandler.removeCallbacksAndMessages(null);
        cancelPendingTest();
        testExecutor.shutdownNow();
        saveExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (scopeDialog != null) outState.putBundle(STATE_SCOPE_EDITOR, TranslationScopeEditor.saveState(scopeDialog));
        else if (pendingScopeEditor != null) outState.putBundle(STATE_SCOPE_EDITOR, pendingScopeEditor);
        if (persistedConfigInvalid || !hasUnsavedChanges) {
            return;
        }
        Bundle draft = new Bundle();
        EditText[] fields = configurationFields();
        for (int i = 0; i < fields.length; i++) {
            draft.putString("field_" + i, fields[i].getText().toString());
        }
        draft.putBoolean("enabled", enabledInput.isChecked());
        draft.putString("scope", scopeDraft.toJson());
        draft.putBoolean("logging", loggingInput.isChecked());
        stashCurrentKeyDraft();
        draft.putBoolean("streaming", streamingInput.isChecked());
        draft.putString("protocol", selectedProtocol);
        draft.putString("last_model_protocol", lastModelProtocol);
        draft.putString("last_traditional_protocol", lastTraditionalProtocol);
        draft.putString("model_api_key", modelApiKeyDraft);
        draft.putString("google_api_key", googleApiKeyDraft);
        draft.putString("language", selectedTargetLanguage());
        draft.putString("baseline_protocol", baselineProtocol);
        draft.putString("baseline_language", baselineTargetLanguage);
        draft.putBoolean("dirty", hasUnsavedChanges);
        outState.putBundle(STATE_DRAFT, draft);
    }

    private void restoreDraft(@Nullable Bundle savedState) {
        Bundle draft = savedState == null ? null : savedState.getBundle(STATE_DRAFT);
        if (draft == null || !draft.getBoolean("dirty") || persistedConfigInvalid) {
            return;
        }
        loadingUi = true;
        try {
            EditText[] fields = configurationFields();
            for (int i = 0; i < fields.length; i++) {
                fields[i].setText(draft.getString("field_" + i));
            }
            modelApiKeyDraft = draft.getString("model_api_key", "");
            googleApiKeyDraft = draft.getString("google_api_key", "");
            enabledInput.setChecked(draft.getBoolean("enabled"));
            scopeDraft = TranslationScope.parse(draft.getString("scope"));
            updateScopeSummary();
            loggingInput.setChecked(draft.getBoolean("logging", Config.DEF_LOGGING_ENABLED));
            selectedProtocol = draft.getString("protocol", Config.DEF_PROTOCOL);
            lastModelProtocol = draft.getString("last_model_protocol", Config.DEF_PROTOCOL);
            lastTraditionalProtocol = draft.getString("last_traditional_protocol", Config.PROTOCOL_GOOGLE_WEB);
            streamingInput.setChecked(draft.getBoolean("streaming"));
            String language = draft.getString("language");
            ensureTargetLanguageAvailable(language);
            targetLanguageSpinner.setSelection(targetLanguagePosition(language));
            baselineProtocol = draft.getString("baseline_protocol");
            baselineTargetLanguage = draft.getString("baseline_language");
            hasUnsavedChanges = draft.getBoolean("dirty");
            formGeneration++;
            applyServiceSelectionUi();
        } finally {
            loadingUi = false;
        }
    }

    // ------------------------------------------------------------ 服务连接

    @Override
    public void onServiceConnected(@NonNull XposedService connectedService) {
        if (!started || destroyed || prefs == null || service == connectedService) {
            return;
        }
        service = connectedService;
        subscribedConnectionGeneration = XposedServiceConnectionHolder.connectionGeneration();
        serviceGeneration++;
        syncJobGeneration++;
        syncInProgress = false;
        try {
            remotePrefs = connectedService.getRemotePreferences(Config.GROUP);
        } catch (Throwable t) {
            remotePrefs = null;
            ProjectLog.warn("settings sync access status=FAILED exception="
                    + t.getClass().getSimpleName());
            updateStatus(getString(R.string.status_sync_pending));
            updateSaveButtonState();
            return;
        }
        startServiceSync();
    }

    private void startServiceSync() {
        if (!started || destroyed || service == null || remotePrefs == null
                || !configurationLoaded || persistence.isLoading()
                || saveInProgress || syncInProgress || scopeDialog != null || pendingScopeEditor != null
                || syncAttemptGeneration == serviceGeneration) {
            return;
        }
        // One attempt per actual connection generation, not per Activity start/replay.
        syncAttemptGeneration = serviceGeneration;
        final long generation = serviceGeneration;
        final long importFormGeneration = formGeneration;
        final long job = ++syncJobGeneration;
        final XposedService connectedService = service;
        final SharedPreferences local = prefs;
        final SharedPreferences remote = remotePrefs;
        syncInProgress = true;
        updateSaveButtonState();
        updateStatus(getString(R.string.status_syncing));
        ProjectLog.info("settings sync start");
        try {
            saveExecutor.execute(() -> {
                final ConfigurationSync.Result result;
                final ConfigurationSync.LocalState localState;
                synchronized (PreferenceCommit.class) {
                    if (destroyed || generation != serviceGeneration) {
                        ProjectLog.info("settings sync end status=CANCELLED");
                        return;
                    }
                    result = ConfigurationSync.synchronize(local, remote);
                    localState = ConfigurationSync.loadLocal(local);
                    recordConfigurationResult("sync", result, localState.snapshot);
                }
                persistence.post(() -> {
                    if (!started || destroyed || local != prefs) {
                        return;
                    }
                    // Refresh only confirmed authority; never load a failed initial import.
                    boolean localConfirmed = result.imported()
                            || result.direction == ConfigurationSync.Direction.EXPORT;
                    if (localConfirmed && !saveInProgress && !hasUnsavedChanges
                            && importFormGeneration == formGeneration) {
                        applyLocalState(localState, true);
                    }
                    if (generation != serviceGeneration || job != syncJobGeneration
                            || remote != remotePrefs) {
                        return;
                    }
                    syncInProgress = false;
                    if (localState.poisoned) {
                        showInvalidSavedConfig();
                        showPersistenceFailure(true,
                                getString(R.string.status_save_persist_failed));
                        return;
                    }
                    if (result.status == ConfigurationSync.Status.INVALID_SOURCE) {
                        // Invalid remote data cannot invalidate/erase the local draft.
                        if (result.direction != ConfigurationSync.Direction.IMPORT) {
                            showInvalidSavedConfig();
                        }
                        updateSaveButtonState();
                        updateStatus(getString(R.string.status_invalid_saved_config));
                        return;
                    }
                    updateSaveButtonState();
                    updateStatus(result.succeeded()
                            ? getString(R.string.status_connected,
                                    connectedService.getFrameworkVersion(),
                                    connectedService.getApiVersion())
                            : getString(R.string.status_sync_failed));
                });
            });
        } catch (Throwable t) {
            ProjectLog.warn("settings sync end status=FAILED exception="
                    + t.getClass().getSimpleName());
            syncInProgress = false;
            updateSaveButtonState();
            updateStatus(getString(R.string.status_sync_failed));
        }
    }

    @Override
    public void onServiceDied(@NonNull XposedService deadService) {
        if (!started || destroyed || service != deadService) {
            return;
        }
        service = null;
        remotePrefs = null;
        serviceGeneration++;
        syncJobGeneration++;
        syncInProgress = false;
        updateSaveButtonState();
        updateStatus(getString(R.string.status_local_ready));
    }

    // ------------------------------------------------------------ UI 构建

    @SuppressWarnings("deprecation") // Platform ActionBar dispatches its height via legacy content insets.
    private View buildContentView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        statusText = new TextView(this);
        statusText.setTextSize(12f);
        root.addView(statusText, matchWrap());

        enabledInput = new Switch(this);
        enabledHint = addToggle(root, enabledInput, SettingsToggleText.Setting.TRANSLATION);

        scopeButton = new Button(this);
        scopeButton.setText(R.string.scope_title);
        scopeButton.setOnClickListener(view -> openScopeEditor());
        root.addView(scopeButton, matchWrap());
        scopeSummary = new TextView(this);
        scopeSummary.setTextSize(12f);
        root.addView(scopeSummary, matchWrap());
        updateScopeSummary();

        loggingInput = new Switch(this);
        loggingHint = addToggle(root, loggingInput, SettingsToggleText.Setting.LOGGING);
        TextView loggingPrivacy = new TextView(this);
        loggingPrivacy.setTextSize(12f);
        loggingPrivacy.setText(R.string.hint_logging_privacy);
        root.addView(loggingPrivacy, matchWrap());

        // 翻译服务选择：顶部单选组切换「模型翻译」/「传统翻译」，下方下拉框显示对应服务列表。
        TextView protocolLabel = new TextView(this);
        protocolLabel.setText(R.string.label_protocol);
        protocolLabel.setPadding(0, dp(8), 0, 0);
        root.addView(protocolLabel, matchWrap());

        LinearLayout serviceContainer = new LinearLayout(this);
        serviceContainer.setOrientation(LinearLayout.VERTICAL);
        serviceListContainer = serviceContainer;

        serviceGroupRadio = new RadioGroup(this);
        serviceGroupRadio.setOrientation(LinearLayout.HORIZONTAL);
        modelGroupRadio = new RadioButton(this);
        modelGroupRadio.setId(View.generateViewId());
        modelGroupRadio.setText(R.string.group_model_translation);
        traditionalGroupRadio = new RadioButton(this);
        traditionalGroupRadio.setId(View.generateViewId());
        traditionalGroupRadio.setText(R.string.group_traditional_translation);
        LinearLayout.LayoutParams radioParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        serviceGroupRadio.addView(modelGroupRadio, radioParams);
        serviceGroupRadio.addView(traditionalGroupRadio, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        serviceGroupRadio.setOnCheckedChangeListener((group, checkedId) -> {
            if (loadingUi || !configurationLoaded || persistedConfigInvalid) {
                return;
            }
            if (checkedId == modelGroupRadio.getId()) {
                selectServiceGroup(false);
            } else if (checkedId == traditionalGroupRadio.getId()) {
                selectServiceGroup(true);
            }
        });
        serviceContainer.addView(serviceGroupRadio, matchWrap());

        modelAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, MODEL_LABELS);
        modelAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        String[] traditionalLabels = {
                getString(R.string.service_google_web),
                getString(R.string.service_google_api)
        };
        traditionalAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, traditionalLabels);
        traditionalAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        serviceSpinner = new Spinner(this);
        serviceSpinner.setAdapter(modelAdapter);
        serviceSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (loadingUi || !configurationLoaded || persistedConfigInvalid) {
                    return;
                }
                String[] list = Config.isTraditionalProtocol(selectedProtocol)
                        ? TRADITIONAL_PROTOCOLS : MODEL_PROTOCOLS;
                if (position >= 0 && position < list.length) {
                    selectProtocol(list[position]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        serviceContainer.addView(serviceSpinner, matchWrap());
        root.addView(serviceContainer, matchWrap());

        serviceHintView = new TextView(this);
        serviceHintView.setTextSize(12f);
        serviceHintView.setText(R.string.hint_protocol);
        root.addView(serviceHintView, matchWrap());

        LinearLayout streamingBox = new LinearLayout(this);
        streamingBox.setOrientation(LinearLayout.VERTICAL);
        streamingSection = streamingBox;
        streamingInput = new Switch(this);
        streamingHint = addToggle(streamingBox, streamingInput, SettingsToggleText.Setting.STREAMING);
        root.addView(streamingBox, matchWrap());

        TextView toggleDraftHint = new TextView(this);
        toggleDraftHint.setTextSize(12f);
        toggleDraftHint.setText(R.string.hint_switch_draft);
        root.addView(toggleDraftHint, matchWrap());

        // 注意：TYPE_TEXT_VARIATION_* 必须与 TYPE_CLASS_TEXT 组合使用。
        LinearLayout urlBox = new LinearLayout(this);
        urlBox.setOrientation(LinearLayout.VERTICAL);
        urlSection = urlBox;
        urlInput = addField(urlBox, getString(R.string.label_api_url),
                getString(R.string.hint_api_url),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        root.addView(urlBox, matchWrap());

        LinearLayout keyBox = new LinearLayout(this);
        keyBox.setOrientation(LinearLayout.VERTICAL);
        keySection = keyBox;
        keyInput = addField(keyBox, getString(R.string.label_api_key), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(keyBox, matchWrap());

        LinearLayout modelBox = new LinearLayout(this);
        modelBox.setOrientation(LinearLayout.VERTICAL);
        modelSection = modelBox;
        modelInput = addField(modelBox, getString(R.string.label_model), Config.DEF_MODEL,
                InputType.TYPE_CLASS_TEXT);
        root.addView(modelBox, matchWrap());

        TextView targetLanguageLabel = new TextView(this);
        targetLanguageLabel.setText(R.string.label_target_language);
        targetLanguageLabel.setPadding(0, dp(8), 0, 0);
        root.addView(targetLanguageLabel, matchWrap());
        targetLanguageSpinner = new Spinner(this);
        targetLanguageValues.clear();
        targetLanguageValues.addAll(Arrays.asList(TARGET_LANGUAGE_VALUES));
        String[] labels = chineseUi ? TARGET_LANGUAGE_LABELS_ZH : TARGET_LANGUAGE_LABELS_EN;
        targetLanguageAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, new ArrayList<>(Arrays.asList(labels)));
        targetLanguageAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        targetLanguageSpinner.setAdapter(targetLanguageAdapter);
        targetLanguageSpinner.setSelection(targetLanguagePosition(Config.DEF_TARGET_LANG));
        targetLanguageSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                markSpinnerDirty();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                markSpinnerDirty();
            }
        });
        root.addView(targetLanguageSpinner, matchWrap());

        LinearLayout headersBox = new LinearLayout(this);
        headersBox.setOrientation(LinearLayout.VERTICAL);
        headersSection = headersBox;
        headersInput = addField(headersBox, getString(R.string.label_headers), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(headersBox, matchWrap());

        LinearLayout promptBox = new LinearLayout(this);
        promptBox.setOrientation(LinearLayout.VERTICAL);
        systemPromptSection = promptBox;
        systemPromptInput = addField(promptBox, getString(R.string.label_system_prompt),
                getString(R.string.hint_system_prompt),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(promptBox, matchWrap());
        timeoutInput = addField(root, getString(R.string.label_timeout),
                String.valueOf(Config.DEF_TIMEOUT_MS), InputType.TYPE_CLASS_NUMBER);
        concurrencyInput = addField(root, getString(R.string.label_concurrency),
                String.valueOf(Config.DEF_MAX_CONCURRENCY), InputType.TYPE_CLASS_NUMBER);


        testTextInput = addField(root, getString(R.string.label_test_text),
                getString(R.string.hint_test_text),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        fieldHints = new CharSequence[configurationFields().length];
        EditText[] fields = configurationFields();
        for (int i = 0; i < fields.length; i++) {
            fieldHints[i] = fields[i].getHint();
        }

        TextView privacy = new TextView(this);
        privacy.setTextSize(12f);
        privacy.setText(R.string.privacy_notice);
        root.addView(privacy, matchWrap());

        saveButton = new Button(this);
        saveButton.setText(R.string.button_save);
        saveButton.setEnabled(false);
        saveButton.setOnClickListener(v -> save());
        root.addView(saveButton, matchWrap());

        resetButton = new Button(this);
        resetButton.setText(R.string.button_reset_saved_settings);
        resetButton.setVisibility(View.GONE);
        resetButton.setOnClickListener(v -> confirmResetSavedSettings());
        root.addView(resetButton, matchWrap());

        LinearLayout testRow = new LinearLayout(this);
        testRow.setOrientation(LinearLayout.HORIZONTAL);

        configCheckButton = new Button(this);
        configCheckButton.setText(R.string.button_config_check);
        configCheckButton.setOnClickListener(v -> runSelfCheck());
        testRow.addView(configCheckButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        testConnectionButton = new Button(this);
        testConnectionButton.setText(R.string.button_test_connection);
        testConnectionButton.setOnClickListener(v -> runTestTranslation(true));
        testRow.addView(testConnectionButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        testTranslationButton = new Button(this);
        testTranslationButton.setText(R.string.button_test_translation);
        testTranslationButton.setOnClickListener(v -> runTestTranslation(false));
        testRow.addView(testTranslationButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(testRow, matchWrap());

        resultText = new TextView(this);
        resultText.setTextSize(12f);
        resultText.setPadding(0, dp(8), 0, 0);
        resultText.setTextIsSelectable(true);
        root.addView(resultText, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            // These content insets include the native ActionBar, unlike raw system-bar bounds.
            // Pad the viewport so its first/last controls remain reachable at the scroll limits.
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private TextView addToggle(LinearLayout parent, Switch input, SettingsToggleText.Setting setting) {
        input.setShowText(false);
        input.setTextSize(16f);
        input.setMinimumHeight(dp(48));
        parent.addView(input, matchWrap());
        TextView hint = new TextView(this);
        hint.setTextSize(12f);
        parent.addView(hint, matchWrap());
        input.setOnCheckedChangeListener((button, checked) -> {
            updateToggleText(input, hint, setting);
            markDirty();
        });
        updateToggleText(input, hint, setting);
        return hint;
    }

    private void selectServiceGroup(boolean traditional) {
        String target = traditional ? lastTraditionalProtocol : lastModelProtocol;
        selectProtocol(target);
    }

    private void selectProtocol(String next) {
        if (sameValue(next, selectedProtocol)) {
            return;
        }
        stashCurrentKeyDraft();
        selectedProtocol = next;
        if (Config.isTraditionalProtocol(next)) {
            lastTraditionalProtocol = next;
        } else if (Config.isModelProtocol(next)) {
            lastModelProtocol = next;
        }
        boolean wasLoading = loadingUi;
        loadingUi = true;
        try {
            applyServiceSelectionUi();
        } finally {
            loadingUi = wasLoading;
        }
        markSpinnerDirty();
    }

    private static int indexOfProtocol(String[] protocols, @Nullable String value) {
        if (value == null) return AdapterView.INVALID_POSITION;
        for (int i = 0; i < protocols.length; i++) {
            if (protocols[i].equals(value)) return i;
        }
        return AdapterView.INVALID_POSITION;
    }

    private void stashCurrentKeyDraft() {
        if (keyInput == null) {
            return;
        }
        String value = keyInput.getText().toString();
        if (Config.PROTOCOL_GOOGLE_API.equals(selectedProtocol)) {
            googleApiKeyDraft = value;
        } else if (Config.isModelProtocol(selectedProtocol)) {
            modelApiKeyDraft = value;
        }
    }

    private void applyServiceSelectionUi() {
        boolean model = Config.isModelProtocol(selectedProtocol);
        boolean googleWeb = Config.PROTOCOL_GOOGLE_WEB.equals(selectedProtocol);
        boolean googleApi = Config.PROTOCOL_GOOGLE_API.equals(selectedProtocol);
        boolean traditional = googleWeb || googleApi;

        if (serviceGroupRadio != null) {
            if (traditional) {
                serviceGroupRadio.check(traditionalGroupRadio.getId());
            } else if (model) {
                serviceGroupRadio.check(modelGroupRadio.getId());
            } else {
                serviceGroupRadio.clearCheck();
            }
        }
        if (serviceSpinner != null) {
            ArrayAdapter<String> targetAdapter = traditional ? traditionalAdapter : modelAdapter;
            if (serviceSpinner.getAdapter() != targetAdapter) {
                serviceSpinner.setAdapter(targetAdapter);
            }
            int pos = traditional
                    ? indexOfProtocol(TRADITIONAL_PROTOCOLS, selectedProtocol)
                    : indexOfProtocol(MODEL_PROTOCOLS, selectedProtocol);
            serviceSpinner.setSelection(pos, false);
        }

        if (serviceHintView != null) {
            if (googleWeb) {
                serviceHintView.setText(R.string.hint_google_web);
            } else if (googleApi) {
                serviceHintView.setText(R.string.hint_google_api);
            } else {
                serviceHintView.setText(R.string.hint_protocol);
            }
        }
        setSectionVisible(streamingSection, model);
        setSectionVisible(urlSection, model);
        setSectionVisible(keySection, model || googleApi);
        setSectionVisible(modelSection, model);
        setSectionVisible(headersSection, model);
        setSectionVisible(systemPromptSection, model);

        if (keyInput != null) {
            String targetKey = googleApi ? googleApiKeyDraft : model ? modelApiKeyDraft : "";
            if (!targetKey.equals(keyInput.getText().toString())) {
                keyInput.setText(targetKey);
            }
        }
        updateStreamingAvailability();
    }

    private static void setSectionVisible(@Nullable View view, boolean visible) {
        if (view != null) {
            view.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void updateToggleText(Switch input, TextView hint, SettingsToggleText.Setting setting) {
        SettingsToggleText copy = SettingsToggleText.select(setting, input.isChecked(),
                configurationLoaded, persistedConfigInvalid, selectedProtocol);
        input.setText(getString(R.string.switch_title_state, getString(setting.title), getString(copy.state)));
        hint.setText(copy.description);
    }

    private void updateScopeSummary() {
        scopeSummary.setText(getString(R.string.scope_summary,
                getString(scopeDraft.defaultTranslate ? R.string.scope_default_translate
                        : R.string.scope_default_do_not_translate),
                scopeDraft.servers.size(), scopeDraft.channels.size()));
    }

    /** Shared by the button and entry, including lifecycle and persistence exclusion. */
    private boolean canOpenScopeEditor() {
        return started && !destroyed && configurationLoaded && !persistedConfigInvalid
                && !persistence.isLoading() && scopeDialog == null && !saveInProgress && !syncInProgress;
    }

    private void openScopeEditor() {
        if (!canOpenScopeEditor()) return;
        Bundle restore = pendingScopeEditor;
        pendingScopeEditor = null;
        TranslationScope initial = restore == null ? scopeDraft
                : TranslationScope.parse(restore.getString("scope"));
        scopeDialog = TranslationScopeEditor.show(this, initial, updated -> {
            scopeDraft = updated;
            updateScopeSummary();
            markDirty();
        });
        if (restore != null) TranslationScopeEditor.restoreState(scopeDialog, restore);
        scopeDialog.setOnDismissListener(dialog -> {
            scopeDialog = null;
            updateSaveButtonState();
            if (started && !destroyed && pendingScopeEditor == null) startServiceSync();
        });
        updateSaveButtonState();
    }

    private EditText addField(LinearLayout parent, String label, String hint, int inputType) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setPadding(0, dp(8), 0, 0);
        parent.addView(tv, matchWrap());

        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(inputType);
        parent.addView(et, matchWrap());
        return et;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }



    private void installDirtyTracking() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                markDirty();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        urlInput.addTextChangedListener(watcher);
        keyInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!loadingUi) {
                    stashCurrentKeyDraft();
                }
                markDirty();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        modelInput.addTextChangedListener(watcher);
        headersInput.addTextChangedListener(watcher);
        systemPromptInput.addTextChangedListener(watcher);
        timeoutInput.addTextChangedListener(watcher);
        concurrencyInput.addTextChangedListener(watcher);
        testTextInput.addTextChangedListener(watcher);
    }

    private void markDirty() {
        if (!loadingUi && configurationLoaded && !persistedConfigInvalid) {
            formGeneration++;
            hasUnsavedChanges = true;
        }
    }

    private void markSpinnerDirty() {
        if (loadingUi || !configurationLoaded || persistedConfigInvalid) {
            return;
        }
        String protocol = selectedProtocol;
        String targetLanguage = selectedTargetLanguage();
        if (!sameValue(protocol, baselineProtocol)
                || !sameValue(targetLanguage, baselineTargetLanguage)) {
            formGeneration++;
            hasUnsavedChanges = true;
        }
    }

    private static boolean sameValue(@Nullable String left, @Nullable String right) {
        return left == null ? right == null : left.equals(right);
    }

    private void updateStreamingAvailability() {
        if (streamingInput != null) {
            streamingInput.setEnabled(configurationLoaded && !persistedConfigInvalid
                    && Protocols.supportsStreaming(selectedProtocol));
            updateToggleText(streamingInput, streamingHint, SettingsToggleText.Setting.STREAMING);
        }
    }

    /** 显示旧配置中的列表外语言，避免升级后静默改写用户设置。 */
    private void ensureTargetLanguageAvailable(String language) {
        if (language == null || targetLanguageAdapter == null
                || targetLanguageValues.contains(language)) {
            return;
        }
        targetLanguageValues.add(language);
        targetLanguageAdapter.add(getString(R.string.legacy_language));
    }

    private int targetLanguagePosition(String language) {
        return targetLanguageValues.indexOf(language);
    }

    @Nullable
    private String selectedTargetLanguage() {
        int position = targetLanguageSpinner.getSelectedItemPosition();
        return position >= 0 && position < targetLanguageValues.size()
                ? targetLanguageValues.get(position) : null;
    }

    private boolean isChineseSystemLanguage() {
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        return "zh".equalsIgnoreCase(locale.getLanguage());
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------ 读写

    private EditText[] configurationFields() {
        return new EditText[] {urlInput, keyInput, modelInput, headersInput,
                systemPromptInput, timeoutInput, concurrencyInput, testTextInput};
    }

    /** 无效快照的占位值不是用户保存的设置；锁定页面直到用户明确重置。 */
    private void showInvalidSavedConfig() {
        persistedConfigInvalid = true;
        pendingScopeEditor = null;
        if (scopeDialog != null) { scopeDialog.dismiss(); scopeDialog = null; }
        boolean wasLoading = loadingUi;
        loadingUi = true;
        try {
            cancelPendingTest();
            ProjectLog.configure(Config.invalidSnapshot());
            enabledInput.setChecked(false);
            scopeDraft = TranslationScope.ALL;
            scopeSummary.setText("");
            loggingInput.setChecked(false);
            streamingInput.setChecked(false);
            selectedProtocol = null;
            modelApiKeyDraft = "";
            googleApiKeyDraft = "";
            applyServiceSelectionUi();
            targetLanguageSpinner.setSelection(AdapterView.INVALID_POSITION);
            for (EditText field : configurationFields()) {
                field.setText("");
                field.setHint(null);
            }
            baselineProtocol = null;
            baselineTargetLanguage = null;
            hasUnsavedChanges = false;
            resultText.setText("");
        } finally {
            loadingUi = wasLoading;
        }
        updateSaveButtonState();
        updateStatus(getString(R.string.status_invalid_saved_config));
    }

    /** All persisted reads, including poison checks, run on the persistence executor. */
    private void loadIntoUi() {
        final SharedPreferences local = prefs;
        if (local == null || destroyed || persistence.isLoading()) {
            return;
        }
        try {
            persistence.load(local, () -> formGeneration, () -> hasUnsavedChanges,
                    (state, replaceForm) -> {
                        if (destroyed || local != prefs) {
                            return;
                        }
                        applyLocalState(state, replaceForm);
                        updateSaveButtonState();
                        if (pendingScopeEditor != null && started && !persistedConfigInvalid) openScopeEditor();
                        else startServiceSync();
                    });
        } catch (RuntimeException failure) {
            ProjectLog.warn("settings load end status=FAILED exception="
                    + failure.getClass().getSimpleName());
            updateStatus(getString(R.string.status_save_persist_failed));
        }
        updateSaveButtonState();
    }

    private void applyLocalState(ConfigurationSync.LocalState state, boolean replaceForm) {
        configurationLoaded = true;
        if (state.snapshot.configError != null) {
            showInvalidSavedConfig();
            if (state.poisoned) {
                showPersistenceFailure(true, getString(R.string.status_save_persist_failed));
            }
            return;
        }
        persistedConfigInvalid = false;
        ProjectLog.configure(state.snapshot);
        // Draft restoration precedes the asynchronous read. Neither it nor newer edits
        // can be replaced by the completion of an older load/import.
        if (replaceForm) {
            applySnapshot(state.snapshot);
        }
    }

    private void applySnapshot(Config.Snapshot snapshot) {
        loadingUi = true;
        try {
            persistedConfigInvalid = false;
            EditText[] fields = configurationFields();
            for (int i = 0; i < fields.length; i++) {
                fields[i].setHint(fieldHints[i]);
            }
            enabledInput.setChecked(snapshot.enabled);
            scopeDraft = snapshot.translationScope;
            updateScopeSummary();
            loggingInput.setChecked(snapshot.loggingEnabled);
            selectedProtocol = snapshot.protocol;
            if (Config.isTraditionalProtocol(snapshot.protocol)) {
                lastTraditionalProtocol = snapshot.protocol;
            } else if (Config.isModelProtocol(snapshot.protocol)) {
                lastModelProtocol = snapshot.protocol;
            }
            modelApiKeyDraft = Config.DEF_API_KEY.equals(snapshot.apiKey) ? "" : snapshot.apiKey;
            googleApiKeyDraft = Config.DEF_API_KEY.equals(snapshot.googleApiKey) ? "" : snapshot.googleApiKey;
            streamingInput.setChecked(snapshot.streaming);
            setTextOrPlaceholder(urlInput, snapshot.apiUrl, Config.DEF_API_URL);
            setTextOrPlaceholder(modelInput, snapshot.model, Config.DEF_MODEL);
            applyServiceSelectionUi();
            ensureTargetLanguageAvailable(snapshot.targetLang);
            targetLanguageSpinner.setSelection(targetLanguagePosition(snapshot.targetLang));
            setTextOrPlaceholder(headersInput, snapshot.extraHeaders, Config.DEF_EXTRA_HEADERS);
            setTextOrPlaceholder(systemPromptInput, snapshot.systemPrompt, Config.DEF_SYSTEM_PROMPT);
            setTextOrPlaceholder(timeoutInput, String.valueOf(snapshot.timeoutMs),
                    String.valueOf(Config.DEF_TIMEOUT_MS));
            setTextOrPlaceholder(concurrencyInput, String.valueOf(snapshot.maxConcurrency),
                    String.valueOf(Config.DEF_MAX_CONCURRENCY));
            baselineProtocol = snapshot.protocol;
            baselineTargetLanguage = snapshot.targetLang;
            hasUnsavedChanges = false;
        } finally {
            loadingUi = false;
            updateSaveButtonState();
        }
    }

    private void save() {
        if (persistedConfigInvalid) {
            updateStatus(getString(R.string.status_invalid_saved_config));
            return;
        }
        if (!configurationLoaded || persistence.isLoading() || saveInProgress || syncInProgress) {
            return;
        }
        if (!started || destroyed || prefs == null) {
            updateStatus(getString(R.string.status_save_persist_failed));
            return;
        }
        Config.Snapshot snapshot = snapshotFromUi();
        if (snapshot.configError != null) {
            ProjectLog.warn("settings save end status=INVALID_SOURCE");
            updateStatus(getString(R.string.status_invalid_config));
            return;
        }
        commitConfiguration(snapshot);
    }

    private void confirmResetSavedSettings() {
        if (!started || destroyed || !persistedConfigInvalid || persistence.isLoading()
                || saveInProgress || syncInProgress) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.button_reset_saved_settings)
                .setMessage(R.string.confirm_reset_saved_settings)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.button_reset_saved_settings,
                        (dialog, which) -> commitConfiguration(null))
                .show();
    }

    /** 保存与显式重置共用本机提交和远程同步链路；null 仅表示已确认的重置。 */
    private void commitConfiguration(@Nullable Config.Snapshot snapshot) {
        final boolean resetting = snapshot == null;
        final String operation = resetting ? "reset" : "save";
        if (!configurationLoaded || persistence.isLoading() || saveInProgress || syncInProgress
                || resetting != persistedConfigInvalid) {
            return;
        }
        if (!resetting && snapshot.configError != null) {
            updateStatus(getString(R.string.status_invalid_config));
            return;
        }
        final SharedPreferences local = prefs;
        final SharedPreferences remote = remotePrefs;
        final long savedFormGeneration = formGeneration;
        final long savedServiceGeneration = serviceGeneration;
        if (!started || destroyed || local == null) {
            showPersistenceFailure(resetting, getString(R.string.status_save_persist_failed));
            return;
        }

        saveInProgress = true;
        updateSaveButtonState();
        updateStatus(getString(R.string.status_saving));
        if (resetting) {
            resultText.setText(R.string.status_resetting);
        }
        ProjectLog.info("settings " + operation + " start");
        try {
            saveExecutor.execute(() -> {
                final ConfigurationSync.Result saveResult;
                final ConfigurationSync.LocalState localState;
                synchronized (PreferenceCommit.class) {
                    saveResult = ConfigurationSync.save(local, remote, snapshot);
                    localState = ConfigurationSync.loadLocal(local);
                    recordConfigurationResult(operation, saveResult, localState.snapshot);
                }
                final boolean localResult = saveResult.localCommitted;
                final boolean remoteResult = remote != null && saveResult.succeeded();
                final Throwable saveFailure = saveResult.failure;
                final PreferenceCommit.Result commitResult = saveResult.transaction;
                persistence.post(() -> {
                    if (!started || destroyed || local != prefs) {
                        return;
                    }
                    saveInProgress = false;
                    updateSaveButtonState();
                    if (!localResult) {
                        if (localState.poisoned) {
                            showInvalidSavedConfig();
                        }
                        String detail = saveFailure == null
                                ? getString(R.string.status_save_persist_failed)
                                : getString(R.string.status_save_failed,
                                        saveFailure.getClass().getSimpleName());
                        if (commitResult != null && commitResult.rollbackFailed) {
                            // Only fixed labels and exception classes, never values/messages.
                            detail += "\n" + (chineseUi ? "回滚：" : "Rollback: ")
                                    + (commitResult.rollbackFailure == null
                                            ? getString(R.string.status_save_persist_failed)
                                            : getString(R.string.status_save_failed,
                                                    commitResult.rollbackFailure.getClass()
                                                            .getSimpleName()));
                        }
                        showPersistenceFailure(resetting || persistedConfigInvalid, detail);
                    } else if (resetting) {
                        applyLocalState(localState,
                                !hasUnsavedChanges && savedFormGeneration == formGeneration);
                        String status = getString(remoteResult && remote == remotePrefs
                                && savedServiceGeneration == serviceGeneration
                                ? R.string.status_reset_saved_restart
                                : remote == null ? R.string.status_reset_sync_pending
                                        : R.string.status_reset_sync_failed);
                        resultText.setText(status);
                        updateStatus(status);
                    } else {
                        if (savedFormGeneration == formGeneration) {
                            baselineProtocol = snapshot.protocol;
                            baselineTargetLanguage = snapshot.targetLang;
                            hasUnsavedChanges = false;
                        }
                        toast(getString(R.string.toast_saved));
                        updateStatus(getString(remoteResult && remote == remotePrefs
                                && savedServiceGeneration == serviceGeneration
                                ? R.string.status_saved_restart : R.string.status_sync_pending));
                    }
                    // A new connection blocked by this save gets its one sync attempt;
                    // this is not a retry against the already attempted remote store.
                    if (service != null && savedServiceGeneration != serviceGeneration) {
                        startServiceSync();
                    }
                });
            });
        } catch (Throwable t) {
            ProjectLog.warn("settings " + operation + " end status=FAILED exception="
                    + t.getClass().getSimpleName());
            saveInProgress = false;
            updateSaveButtonState();
            showPersistenceFailure(resetting, getString(R.string.status_save_failed,
                    t.getClass().getSimpleName()));
        }
    }

    /** Called under the persistence monitor; only confirmed local commits may change the gate. */
    private static void recordConfigurationResult(String operation, ConfigurationSync.Result result,
                                                  Config.Snapshot confirmedLocal) {
        if (result.localCommitted) {
            ProjectLog.configure(confirmedLocal);
        }
        String message = "settings " + operation + " end status=" + result.status.name()
                + " direction=" + (result.direction == null ? "NONE" : result.direction.name())
                + " localCommitted=" + result.localCommitted;
        if (result.failure != null) {
            message += " exception=" + result.failure.getClass().getSimpleName();
        }
        if (result.transaction != null && result.transaction.rollbackFailed) {
            message += " rollbackFailed=true";
            if (result.transaction.rollbackFailure != null) {
                message += " rollbackException="
                        + result.transaction.rollbackFailure.getClass().getSimpleName();
            }
        }
        if (result.succeeded()) {
            ProjectLog.info(message);
        } else {
            ProjectLog.warn(message);
        }
    }

    private void showPersistenceFailure(boolean resetting, String detail) {
        if (resetting) {
            resultText.setText(getString(R.string.status_reset_failed, detail));
        }
        updateStatus(detail);
    }

    private void updateSaveButtonState() {
        boolean available = started && !destroyed && prefs != null && configurationLoaded
                && !persistence.isLoading() && !saveInProgress && !syncInProgress;
        boolean formAvailable = configurationLoaded && !persistedConfigInvalid;
        if (saveButton != null) {
            saveButton.setEnabled(available && !persistedConfigInvalid);
        }
        if (resetButton != null) {
            resetButton.setVisibility(persistedConfigInvalid ? View.VISIBLE : View.GONE);
            resetButton.setEnabled(available && persistedConfigInvalid);
        }
        enabledInput.setEnabled(formAvailable);
        scopeButton.setEnabled(canOpenScopeEditor());
        scopeSummary.setVisibility(persistedConfigInvalid ? View.INVISIBLE : View.VISIBLE);
        loggingInput.setEnabled(formAvailable);
        updateToggleText(enabledInput, enabledHint, SettingsToggleText.Setting.TRANSLATION);
        updateToggleText(loggingInput, loggingHint, SettingsToggleText.Setting.LOGGING);
        if (serviceListContainer != null) {
            serviceListContainer.setVisibility(persistedConfigInvalid ? View.INVISIBLE : View.VISIBLE);
        }
        if (modelGroupRadio != null) {
            modelGroupRadio.setEnabled(formAvailable);
        }
        if (traditionalGroupRadio != null) {
            traditionalGroupRadio.setEnabled(formAvailable);
        }
        if (serviceSpinner != null) {
            serviceSpinner.setEnabled(formAvailable);
        }
        targetLanguageSpinner.setEnabled(formAvailable);
        targetLanguageSpinner.setVisibility(persistedConfigInvalid ? View.INVISIBLE : View.VISIBLE);
        for (EditText field : configurationFields()) {
            field.setEnabled(formAvailable);
        }
        updateStreamingAvailability();
        setTestButtonsEnabled(testFuture == null);
    }

    private static Object parseIntInput(EditText editText, int defaultValue) {
        String value = editText.getText().toString().trim();
        if (value.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return value;
        }
    }

    private static String textOrDefault(EditText editText, String defaultValue) {
        String value = editText.getText().toString().trim();
        return value.isEmpty() ? defaultValue : value;
    }

    /** 值等于默认值时清空输入框，灰色占位符（hint）展示默认值；自定义值才写入。 */
    private static void setTextOrPlaceholder(EditText field, String value, String def) {
        field.setText(def.equals(value) ? "" : value);
    }

    private static String promptOrDefault(EditText editText, String defaultValue) {
        String value = editText.getText().toString();
        return value.trim().isEmpty() ? defaultValue : value;
    }


    private Config.Snapshot snapshotFromUi() {
        if (persistedConfigInvalid) {
            return Config.invalidSnapshot();
        }
        MemoryPrefs memoryPrefs = new MemoryPrefs();
        memoryPrefs.put(Config.KEY_ENABLED, enabledInput.isChecked());
        memoryPrefs.put(Config.KEY_TRANSLATION_SCOPE, scopeDraft.toJson());
        memoryPrefs.put(Config.KEY_LOGGING_ENABLED, loggingInput.isChecked());
        stashCurrentKeyDraft();
        memoryPrefs.put(Config.KEY_PROTOCOL, selectedProtocol);
        memoryPrefs.put(Config.KEY_STREAMING, streamingInput.isChecked());
        memoryPrefs.put(Config.KEY_API_URL, textOrDefault(urlInput, Config.DEF_API_URL));
        memoryPrefs.put(Config.KEY_API_KEY, modelApiKeyDraft.trim());
        memoryPrefs.put(Config.KEY_GOOGLE_API_KEY, googleApiKeyDraft.trim());
        memoryPrefs.put(Config.KEY_MODEL, textOrDefault(modelInput, Config.DEF_MODEL));
        memoryPrefs.put(Config.KEY_TARGET_LANG, selectedTargetLanguage());
        memoryPrefs.put(Config.KEY_EXTRA_HEADERS, headersInput.getText().toString());
        memoryPrefs.put(Config.KEY_SYSTEM_PROMPT,
                promptOrDefault(systemPromptInput, Config.DEF_SYSTEM_PROMPT));
        memoryPrefs.put(Config.KEY_TIMEOUT_MS, parseIntInput(timeoutInput, Config.DEF_TIMEOUT_MS));
        memoryPrefs.put(Config.KEY_MAX_CONCURRENCY,
                parseIntInput(concurrencyInput, Config.DEF_MAX_CONCURRENCY));
        return Config.read(memoryPrefs);
    }

    /** 离线配置检查：不发网络请求。 */
    private void runSelfCheck() {
        if (persistedConfigInvalid) {
            updateStatus(getString(R.string.status_invalid_saved_config));
            return;
        }
        if (!started || destroyed || !configurationLoaded || persistence.isLoading()
                || saveInProgress || syncInProgress || testFuture != null) {
            return;
        }
        showResult(ApiTester.selfCheck(snapshotFromUi()));
    }

    /**
     * 真实请求测试，使用本页面独立的单任务 executor。
     *
     * @param connectionTest true=由 ApiTester 选择固定探针，false=翻译测试文本输入框
     */
    private void runTestTranslation(boolean connectionTest) {
        if (!started || destroyed || !configurationLoaded || persistence.isLoading()
                || persistedConfigInvalid || saveInProgress || syncInProgress
                || testFuture != null) {
            return;
        }
        Config.Snapshot snapshot = snapshotFromUi();
        final String text = testTextInput.getText().toString();
        if (!connectionTest && text.trim().isEmpty()) {
            resultText.setText(R.string.status_enter_test_text);
            return;
        }

        final long generation = ++testGeneration;
        resultText.setText(R.string.status_requesting);
        setTestButtonsEnabled(false);

        final ApiTester.Call call = ApiTester.newCall(snapshot,
                connectionTest ? ApiTester.TestKind.CONNECTION : ApiTester.TestKind.TRANSLATION,
                text);
        testCall = call;
        FutureTask<ApiTester.Result> task = new FutureTask<ApiTester.Result>(call) {
            @Override
            protected void done() {
                final ApiTester.Result result;
                final Throwable failure;
                try {
                    result = get();
                    failure = null;
                } catch (CancellationException e) {
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    recordUnexpectedTestFailure(e);
                    mainHandler.post(() -> finishTest(generation, this, null, e));
                    return;
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    recordUnexpectedTestFailure(cause);
                    mainHandler.post(() -> finishTest(generation, this, null, cause));
                    return;
                }
                mainHandler.post(() -> finishTest(generation, this, result, failure));
            }
        };
        testFuture = task;
        try {
            testExecutor.execute(task);
        } catch (Throwable t) {
            ProjectLog.warn("settings test submission end status=FAILED exception="
                    + t.getClass().getSimpleName());
            call.cancel();
            task.cancel(true);
            testCall = null;
            testFuture = null;
            setTestButtonsEnabled(true);
            resultText.setText(getString(R.string.status_test_not_started,
                    t.getClass().getSimpleName()));
        }
    }

    private void finishTest(long generation, Future<?> task,
                            @Nullable ApiTester.Result result, @Nullable Throwable failure) {
        if (!started || destroyed || generation != testGeneration || testFuture != task) {
            return;
        }
        testFuture = null;
        testCall = null;
        setTestButtonsEnabled(true);
        if (result != null) {
            showResult(result);
        } else {
            resultText.setText(getString(R.string.status_test_failed_detail,
                    TranslationException.originalMessage(failure)));
            updateStatus(getString(R.string.status_test_failed));
        }
    }

    /** Future boundary diagnostics remain available even when UI delivery is no longer owned. */
    private static void recordUnexpectedTestFailure(Throwable failure) {
        ProjectLog.warn("settings test future ended unexpectedly");
    }

    private void cancelPendingTest() {
        testGeneration++;
        Future<?> pending = testFuture;
        ApiTester.Call call = testCall;
        testFuture = null;
        testCall = null;
        try {
            if (call != null) {
                call.cancel();
            }
        } finally {
            if (pending != null) {
                pending.cancel(true);
            }
        }
        setTestButtonsEnabled(true);
    }

    private void setTestButtonsEnabled(boolean enabled) {
        enabled = enabled && started && !destroyed && configurationLoaded
                && !persistence.isLoading() && !persistedConfigInvalid
                && !saveInProgress && !syncInProgress;
        if (configCheckButton != null) {
            configCheckButton.setEnabled(enabled);
        }
        if (testConnectionButton != null) {
            testConnectionButton.setEnabled(enabled);
        }
        if (testTranslationButton != null) {
            testTranslationButton.setEnabled(enabled);
        }
    }

    private void showResult(ApiTester.Result result) {
        resultText.setText(ApiTestResultFormatter.format(result, this::getString));
        updateStatus(getString(result.ok
                ? R.string.status_test_passed : R.string.status_test_failed));
    }

    private void updateStatus(String status) {
        if (!destroyed && statusText != null) {
            statusText.setText(persistedConfigInvalid
                    ? getString(R.string.status_invalid_saved_config) : status);
        }
    }

    private void toast(String message) {
        if (!destroyed) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }
}
