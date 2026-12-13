package dev.sjaramillo.nemi.ui;

import static android.health.connect.HealthPermissions.READ_STEPS;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.window.BackEvent;
import android.window.OnBackAnimationCallback;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.data.StepsCsv;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Objects;

final class NemiRoute {
    private static final int READ_PERMISSION = 1;
    private static final int IMPORT_DOCUMENT = 2;
    private static final int EXPORT_DOCUMENT = 3;
    private static final int SETTINGS_DURATION_MS = 240;
    private static final int SPLASH_CALLBACK_TIMEOUT_MS = 350;

    private final Activity activity;
    private final HomeViewModel home;
    private final OnBackInvokedCallback dailyStepsBack;
    private final SettingsViewModel settings;
    private final SettingsTransition navigation;
    private final FrameLayout layers;
    private final FrameLayout homeLayer;
    private final ColorDrawable homeScrim = new ColorDrawable(Color.BLACK);
    private final PathInterpolator backPreview = new PathInterpolator(0.1f, 0.1f, 0f, 1f);
    private final TodayProgress todayProgress;
    private final TodayRingMotion ringMotion;
    private final TodayGoalCelebration celebration;
    private final ViewTreeObserver.OnPreDrawListener ringFrames = this::presentRing;
    private final Runnable splashTimeout = this::finishLaunch;
    private final OnBackAnimationCallback settingsBack = new OnBackAnimationCallback() {
        @Override public void onBackStarted(BackEvent event) {
            int edge = event.getSwipeEdge();
            if ((edge == BackEvent.EDGE_LEFT || edge == BackEvent.EDGE_RIGHT)
                    && navigation.startBack(edge == BackEvent.EDGE_RIGHT ? -1 : 1)) {
                cancelSettingsAnimation();
            }
        }

        @Override public void onBackProgressed(BackEvent event) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                navigation.progressBack(backPreview.getInterpolation(event.getProgress()));
                positionSettings();
            } else if (navigation.phase() == SettingsTransition.Phase.SWIPING) {
                navigation.moveTo(SettingsTransition.Frame.REST);
                positionSettings();
            }
        }

        @Override public void onBackCancelled() {
            if (navigation.cancelBack()) {
                settleSettings();
            }
        }

        @Override public void onBackInvoked() {
            closeSettings();
        }
    };
    private final BroadcastReceiver dateChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            home.refresh();
        }
    };
    private boolean settingsBackRegistered;
    private boolean started;
    private boolean waitingForSplash;
    private ValueAnimator settingsAnimation;
    private boolean showPrivacy;
    private boolean revealHealthConnect;
    private boolean openedFromHealthConnect;
    private int homeScroll;
    private int settingsScroll;
    private int dailyStepsScroll;
    private HomeScreen homeScreen;
    private SettingsScreen settingsScreen;
    private DailyStepsScreen dailyStepsScreen;
    private View dailyStepsOriginFocus;
    private Palette palette;
    private Dialog dialog;
    private DialogContent dialogContent;
    private Runnable stopHome;
    private Runnable stopSettings;

    NemiRoute(Activity activity, Bundle saved, HomeViewModel home, SettingsViewModel settings,
            NemiPreferences preferences) {
        this.activity = activity;
        this.home = home;
        dailyStepsBack = () -> home.selectDay(null);
        this.settings = settings;
        celebration = new TodayGoalCelebration(preferences, LocalDate::now);
        navigation = new SettingsTransition(saved != null && saved.getBoolean("settings"));
        layers = new FrameLayout(activity) {
            @Override public boolean onInterceptTouchEvent(MotionEvent event) {
                return navigation.blocksSettingsTouch() || super.onInterceptTouchEvent(event);
            }

            @Override public boolean onTouchEvent(MotionEvent event) {
                return navigation.blocksSettingsTouch() || super.onTouchEvent(event);
            }

            @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
                super.onWindowFocusChanged(hasWindowFocus);
                if (hasWindowFocus && waitingForSplash) {
                    // A launch without a system splash has no exit callback.
                    postDelayed(splashTimeout, SPLASH_CALLBACK_TIMEOUT_MS);
                }
                invalidate();
            }
        };
        homeLayer = new FrameLayout(activity) {
            @Override public boolean onInterceptTouchEvent(MotionEvent event) {
                return navigation.coversHome() || dailyStepsScreen != null || super.onInterceptTouchEvent(event);
            }

            @Override public boolean onTouchEvent(MotionEvent event) {
                return navigation.coversHome() || dailyStepsScreen != null || super.onTouchEvent(event);
            }
        };
        homeScrim.setAlpha(0);
        homeLayer.setForeground(homeScrim);
        layers.addView(homeLayer, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        layers.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> positionSettings());
        if (saved != null) {
            showPrivacy = saved.getBoolean("privacy");
            revealHealthConnect = saved.getBoolean("revealHealthConnect");
            openedFromHealthConnect = saved.getBoolean("openedFromHealthConnect");
            homeScroll = saved.getInt("homeScroll");
            settingsScroll = saved.getInt("settingsScroll");
            dailyStepsScroll = saved.getInt("dailyStepsScroll");
        } else {
            showPrivacy = opensPrivacyPolicy(activity.getIntent());
        }
        LocalDate ringDate = saved != null && saved.containsKey("ringDate")
                ? LocalDate.ofEpochDay(saved.getLong("ringDate")) : null;
        todayProgress = new TodayProgress(ringDate, saved == null ? 0f : saved.getFloat("ringFill"));
        ringMotion = new TodayRingMotion(layers, todayProgress);
        if (navigation.coversHome()) {
            ringMotion.pause(true);
        }
        home.updateFirstDayOfWeek(WeekFields.of(activity.getResources().getConfiguration()
                .getLocales().get(0)).getFirstDayOfWeek());
        if (saved == null) {
            waitingForSplash = true;
            activity.getSplashScreen().setOnExitAnimationListener(splash -> {
                splash.remove();
                finishLaunch();
            });
        }
        activity.setContentView(layers);
        layers.getViewTreeObserver().addOnPreDrawListener(ringFrames);
        render();
    }

    void start() {
        started = true;
        stopHome = home.uiState.observe(ignored -> render());
        stopSettings = settings.uiState.observe(ignored -> render());
        var filter = new IntentFilter();
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        activity.registerReceiver(dateChanges, filter, Context.RECEIVER_NOT_EXPORTED);
    }

    void resume() {
        home.refresh();
    }

    void stop() {
        started = false;
        ringMotion.pause(false);
        homeScreen.stopCelebration();
        stopHome.run();
        stopSettings.run();
        activity.unregisterReceiver(dateChanges);
        if (!navigation.canRebuild()) {
            cancelSettingsAnimation();
            finishSettingsTransition();
        }
    }

    void destroy() {
        activity.getSplashScreen().clearOnExitAnimationListener();
        layers.removeCallbacks(splashTimeout);
        layers.getViewTreeObserver().removeOnPreDrawListener(ringFrames);
        ringMotion.pause(false);
        homeScreen.stopCelebration();
        cancelSettingsAnimation();
        setSettingsBackRegistered(false);
        if (dailyStepsScreen != null) {
            activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(dailyStepsBack);
        }
        dismissDialog();
    }

    void onPermissionResult(int requestCode) {
        if (requestCode == READ_PERMISSION) {
            home.refresh(true);
        }
    }

    void onDocumentResult(int requestCode, int resultCode, Uri uri) {
        if (resultCode != Activity.RESULT_OK || uri == null) {
            return;
        }
        switch (requestCode) {
            case IMPORT_DOCUMENT -> settings.importCsv(uri);
            case EXPORT_DOCUMENT -> settings.exportCsv(uri);
        }
    }

    void handleIntent(Intent intent) {
        showPrivacy = opensPrivacyPolicy(intent);
        render();
    }

    void saveState(Bundle out) {
        rememberScroll();
        boolean restoreSettings = navigation.saveSettings();
        out.putBoolean("settings", restoreSettings);
        out.putBoolean("privacy", showPrivacy);
        out.putBoolean("revealHealthConnect", revealHealthConnect);
        out.putBoolean("openedFromHealthConnect", openedFromHealthConnect);
        out.putInt("homeScroll", homeScroll);
        out.putInt("settingsScroll", restoreSettings ? settingsScroll : 0);
        out.putInt("dailyStepsScroll", dailyStepsScroll);
        if (todayProgress.date() != null) {
            out.putLong("ringDate", todayProgress.date().toEpochDay());
            out.putFloat("ringFill", todayProgress.displayed());
        }
    }

    @SuppressWarnings("deprecation")
    private void launchDocumentPicker(String action, String mimeType, int requestCode, String title) {
        var intent = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType(mimeType);
        if (title != null) {
            intent.putExtra(Intent.EXTRA_TITLE, title);
        }
        activity.startActivityForResult(intent, requestCode);
    }

    private void setSettingsBackRegistered(boolean registered) {
        if (settingsBackRegistered == registered) {
            return;
        }
        var dispatcher = activity.getOnBackInvokedDispatcher();
        if (registered) {
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, settingsBack);
        } else {
            dispatcher.unregisterOnBackInvokedCallback(settingsBack);
        }
        settingsBackRegistered = registered;
    }

    private boolean opensPrivacyPolicy(Intent intent) {
        var component = intent.getComponent();
        return Intent.ACTION_VIEW_PERMISSION_USAGE.equals(intent.getAction()) && component != null
                && (activity.getPackageName() + ".ViewHealthConnectPermissionUsageActivity")
                        .equals(component.getClassName());
    }

    private void openSettings(boolean revealHealth) {
        if (!navigation.open(settingsDirection())) {
            return;
        }
        openedFromHealthConnect = revealHealth;
        revealHealthConnect = revealHealth;
        ringMotion.pause(true);
        homeScreen.stopCelebration();
        if (ValueAnimator.areAnimatorsEnabled()) {
            render();
        }
        settleSettings();
    }

    private void closeSettings() {
        if (!navigation.close(settingsDirection())) {
            return;
        }
        if (settingsScreen != null) {
            settingsScreen.stopInteraction();
        }
        revealHealthConnect = false;
        settings.dismissFileMessage();
        settleSettings();
    }

    private int settingsDirection() {
        return layers.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1;
    }

    private void positionSettings() {
        var frame = navigation.frame();
        float depth = frame.preview() * frame.opacity();
        float homeScale = 1f - 0.025f * depth;
        homeLayer.setScaleX(homeScale);
        homeLayer.setScaleY(homeScale);
        homeScrim.setAlpha(Math.round(38f * depth));
        if (settingsScreen != null) {
            var panel = settingsScreen.root();
            float scale = frame.panelScale();
            panel.setTranslationX(frame.offset() * layers.getWidth());
            panel.setScaleX(scale);
            panel.setScaleY(scale);
            panel.setAlpha(frame.opacity());
            panel.setClipToOutline(frame.preview() > 0f);
            panel.invalidateOutline();
        }
    }

    private void settleSettings() {
        cancelSettingsAnimation();
        var from = navigation.frame();
        var to = navigation.destination();
        if (from.equals(to) || !ValueAnimator.areAnimatorsEnabled()) {
            finishSettingsTransition();
            return;
        }
        var animator = ValueAnimator.ofFloat(0f, 1f);
        settingsAnimation = animator;
        float distance = Math.min(1f, from.distanceTo(to));
        animator.setDuration(Math.max(80, Math.round(SETTINGS_DURATION_MS * distance)));
        animator.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        animator.addUpdateListener(frame -> {
            navigation.moveTo(from.toward(to, frame.getAnimatedFraction()));
            positionSettings();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (settingsAnimation == animation) {
                    settingsAnimation = null;
                    finishSettingsTransition();
                }
            }
        });
        animator.start();
    }

    private void cancelSettingsAnimation() {
        if (settingsAnimation != null) {
            var animator = settingsAnimation;
            settingsAnimation = null;
            animator.cancel();
        }
    }

    private void finishSettingsTransition() {
        boolean closing = navigation.phase() == SettingsTransition.Phase.CLOSING;
        navigation.finish();
        render();
        if (closing) {
            settingsScroll = 0;
            homeScreen.restoreFocus(openedFromHealthConnect);
        }
    }

    private void rememberScroll() {
        if (homeScreen != null) {
            homeScroll = homeScreen.scroll().getScrollY();
        }
        if (settingsScreen != null) {
            settingsScroll = settingsScreen.scroll().getScrollY();
        }
        if (dailyStepsScreen != null) {
            dailyStepsScroll = dailyStepsScreen.layout.scroll.getScrollY();
        }
    }

    private void render() {
        HomeUiState homeState = home.uiState.value();
        ringMotion.update(homeState);
        SettingsUiState settingsState = settings.uiState.value();
        int mode = activity.getResources().getConfiguration().uiMode;
        boolean dark = settingsState.theme().isDark(
                (mode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        Palette colors = dark ? Palette.DARK : Palette.LIGHT;
        if (palette != null && !navigation.canRebuild()) {
            colors = palette;
            dark = colors == Palette.DARK;
        }
        boolean themeChanged = palette != colors;
        if (themeChanged) {
            rememberScroll();
            var controller = activity.getWindow().getDecorView().getWindowInsetsController();
            if (controller != null) {
                int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark ? 0 : lightBars, lightBars);
            }
            palette = colors;
            layers.setBackgroundColor(colors.background());
        }
        boolean settingsCoverHome = navigation.coversHome();
        var detail = settingsCoverHome ? null : homeState.detail();
        boolean covered = settingsCoverHome || detail != null;
        // Keep Home attached so returning from Daily Steps retains the scrolled week chart.
        homeLayer.setVisibility(detail == null ? View.VISIBLE : View.INVISIBLE);
        homeLayer.setImportantForAccessibility(covered
                ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        homeLayer.setDescendantFocusability(covered
                ? FrameLayout.FOCUS_BLOCK_DESCENDANTS : FrameLayout.FOCUS_AFTER_DESCENDANTS);
        if (covered && homeLayer.hasFocus()) {
            homeLayer.clearFocus();
        }
        if (homeScreen == null || themeChanged) {
            if (homeScreen != null) {
                homeScreen.stopCelebration();
            }
            homeLayer.removeAllViews();
            homeScreen = new HomeScreen(activity, colors, this::openSettings,
                    home::previousWeek, home::nextWeek, day -> {
                        dailyStepsOriginFocus = homeScreen.root().findFocus();
                        home.selectDay(day);
                    });
            homeScreen.bind(homeState, todayProgress.displayed());
            homeLayer.addView(homeScreen.root(), new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
            homeScreen.root().requestApplyInsets();
            homeScreen.restoreScroll(homeScroll);
        } else {
            homeScreen.bind(homeState, todayProgress.displayed());
        }
        if (settingsCoverHome) {
            // Clearing a CSV result can rerender the route while Settings is still fading out.
            if (navigation.phase() != SettingsTransition.Phase.CLOSING) {
                renderSettings(settingsState, colors, themeChanged);
            }
        } else if (settingsScreen != null) {
            layers.removeView(settingsScreen.root());
            settingsScreen = null;
        }
        positionSettings();
        setSettingsBackRegistered(settingsCoverHome);
        renderDailySteps(detail, colors, themeChanged);
        updateDialog(settingsState, colors, themeChanged);
        layers.invalidate();
    }

    private boolean presentRing() {
        boolean homeVisible = started && !waitingForSplash && !navigation.coversHome()
                && dailyStepsScreen == null && dialog == null && layers.hasWindowFocus();
        boolean visible = homeVisible && homeScreen.isRingVisible();
        ringMotion.onFrame(homeScreen, visible);
        boolean animationsEnabled = ValueAnimator.areAnimatorsEnabled();
        HomeUiState state = home.uiState.value();
        float displayed = todayProgress.displayed();
        if (!homeVisible || !animationsEnabled || !celebration.atGoal(state, displayed)) {
            homeScreen.stopCelebration();
        }
        if (celebration.shouldPlay(state, displayed, visible, animationsEnabled)) {
            homeScreen.celebrateGoal();
        }
        return true;
    }

    private void finishLaunch() {
        waitingForSplash = false;
        layers.removeCallbacks(splashTimeout);
        layers.invalidate();
    }

    private void renderSettings(SettingsUiState state, Palette colors, boolean themeChanged) {
        if (settingsScreen == null || themeChanged) {
            if (settingsScreen != null) {
                layers.removeView(settingsScreen.root());
            }
            settingsScreen = new SettingsScreen(activity, colors, this::closeSettings,
                    () -> activity.requestPermissions(new String[] {READ_STEPS}, READ_PERMISSION),
                    () -> home.refresh(true), settings::adjustGoal, settings::saveTheme,
                    () -> launchDocumentPicker(Intent.ACTION_OPEN_DOCUMENT, "text/*", IMPORT_DOCUMENT, null),
                    () -> launchDocumentPicker(Intent.ACTION_CREATE_DOCUMENT, "text/csv",
                            EXPORT_DOCUMENT, StepsCsv.fileName(LocalDate.now())),
                    settings::dismissFileMessage);
            settingsScreen.bind(state);
            float cornerRadius = AppComponents.dp(activity, 28);
            settingsScreen.root().setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                            cornerRadius * navigation.frame().preview());
                }
            });
            layers.addView(settingsScreen.root(), new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
            settingsScreen.root().requestApplyInsets();
            settingsScreen.restoreScroll(settingsScroll);
            settingsScreen.focusBack();
        } else {
            settingsScreen.bind(state);
        }
        if (revealHealthConnect) {
            revealHealthConnect = false;
            settingsScreen.revealHealthConnect();
        }
    }

    private void renderDailySteps(DayDetailUiState detail, Palette colors, boolean themeChanged) {
        var dispatcher = activity.getOnBackInvokedDispatcher();
        if (detail == null) {
            if (dailyStepsScreen != null) {
                layers.removeView(dailyStepsScreen.layout.root);
                dailyStepsScreen = null;
                dailyStepsScroll = 0;
                dispatcher.unregisterOnBackInvokedCallback(dailyStepsBack);
                if (dailyStepsOriginFocus == null || !dailyStepsOriginFocus.isShown()
                        || !dailyStepsOriginFocus.requestFocus()) {
                    homeScreen.restoreFocus(false);
                }
                dailyStepsOriginFocus = null;
            }
            return;
        }
        if (dailyStepsScreen == null || themeChanged) {
            if (dailyStepsScreen == null) {
                dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, dailyStepsBack);
            } else {
                layers.removeView(dailyStepsScreen.layout.root);
            }
            dailyStepsScreen = new DailyStepsScreen(activity, colors, dailyStepsBack::onBackInvoked,
                    home::previousDay, home::nextDay);
            dailyStepsScreen.bind(detail);
            var layout = dailyStepsScreen.layout;
            layers.addView(layout.root, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
            layout.root.requestApplyInsets();
            layout.restoreScroll(dailyStepsScroll);
            if (!layout.root.isInTouchMode()) {
                layout.action.requestFocus();
            }
        } else {
            dailyStepsScreen.bind(detail);
        }
    }

    private void updateDialog(SettingsUiState state, Palette colors, boolean themeChanged) {
        DialogContent content = null;
        if (showPrivacy) {
            content = new DialogContent(R.string.privacy_title,
                    activity.getString(R.string.health_connect_privacy_policy));
        } else if (!navigation.coversHome() && state.file().message() != null) {
            content = new DialogContent(R.string.backup_result, state.file().message());
        }
        if (Objects.equals(content, dialogContent) && !themeChanged) {
            return;
        }
        dismissDialog();
        dialogContent = content;
        if (content != null) {
            int title = content.title();
            var heading = activity.getString(title);
            var body = AppComponents.label(activity, content.message(), colors.text());
            dialog = AppComponents.showDialog(activity, colors, heading, body, () -> {
                if (title == R.string.privacy_title) {
                    showPrivacy = false;
                } else {
                    settings.dismissFileMessage();
                }
                render();
            });
        }
    }

    private void dismissDialog() {
        if (dialog != null) {
            dialog.setOnDismissListener(null);
            dialog.dismiss();
            dialog = null;
        }
    }

    private record DialogContent(int title, String message) {}
}
