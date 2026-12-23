package com.robotjatek.wplauncher.AppList;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.net.Uri;

import com.robotjatek.wplauncher.Components.ContextMenu.MenuOption;
import com.robotjatek.wplauncher.Components.InputBox.InputBox;
import com.robotjatek.wplauncher.Components.Layouts.StackLayout.StackLayout;
import com.robotjatek.wplauncher.Components.ListView.ListItem;
import com.robotjatek.wplauncher.Components.ListView.ListView;
import com.robotjatek.wplauncher.Components.ContextMenu.ContextMenu;
import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.Gestures.Gesture;
import com.robotjatek.wplauncher.InternalApps.Settings.OnChangeListener;
import com.robotjatek.wplauncher.LauncherRenderer;
import com.robotjatek.wplauncher.Services.AccentColor;
import com.robotjatek.wplauncher.Services.AppChangeReceiver;
import com.robotjatek.wplauncher.Services.InternalAppsService;
import com.robotjatek.wplauncher.Page;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.Services.ScreenNavigator.ScreenNavigator;
import com.robotjatek.wplauncher.Services.SettingsService;
import com.robotjatek.wplauncher.StartScreen.IPageNavigator;
import com.robotjatek.wplauncher.TileGrid.Position;
import com.robotjatek.wplauncher.Services.TileService;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class AppList implements Page, OnChangeListener<AccentColor>, AppChangeReceiver.IAppChangeListener {

    private static final int PAGE_PADDING_PX = 60;
    private boolean _disposed = false;
    private final Context _context;
    private final TileService _tileService;
    private final IPageNavigator _pageNavigator;
    private final ScreenNavigator _screenNavigator;
    private final SettingsService _settingsService;
    private Size<Integer> _size = new Size<>(-1, -1);
    private final StackLayout _layout;
    private final ListView<App> _list;
    private final InputBox _searchBox;

    public AppList(Context context, IPageNavigator navigator, TileService tileService,
                   InternalAppsService internalAppsService, SettingsService settingsService,
                   AppChangeReceiver appChangeReceiver, ScreenNavigator screenNavigator) {
        _context = context;
        _pageNavigator = navigator;
        _screenNavigator = screenNavigator;
        _tileService = tileService;
        _settingsService = settingsService;
        _settingsService.subscribeToAccentColorChange(this);
        _list = new ListView<>(0, 0, PAGE_PADDING_PX, settingsService::getCurrentTheme);

        _layout = new StackLayout(() -> settingsService.getCurrentTheme().layout());
        _searchBox = new InputBox("Search", this::onSearchTextChanged, screenNavigator, () -> settingsService.getCurrentTheme().inputBox(), context);
        _layout.addChild(_searchBox);
        _layout.addChild(_list);

        var internalApps = internalAppsService.getInternalApps().stream();
        var apps = Stream.concat(loadAppList(), internalApps)
                .sorted(Comparator.comparing(App::name, String.CASE_INSENSITIVE_ORDER)).toList();
        _list.addItems(createItems(apps));
        appChangeReceiver.subscribe(this);
    }

    private void onSearchTextChanged(String query) {
        var lowerQuery = query.toLowerCase();
        _list.filter(lowerQuery);
    }

    @Override
    public void draw(float delta, float[] projMatrix, float[] viewMatrix, QuadRenderer renderer) {
        _layout.draw(delta, projMatrix, viewMatrix, renderer, Position.ZERO, _size);
    }

    public void resetScroll() {
        _list.changeState(_list.IDLE_STATE());
        _list.getScroll().setScrollOffset(0);
    }

    @Override
    public void onSizeChanged(int width, int height) {
        _size = new Size<>(width, height);
        var itemsHeight = _searchBox.measure().height() + StackLayout.TOP_MARGIN_PX;
        var listHeight = height - itemsHeight;
        _list.setSize(new Size<>(width, listHeight));
        _list.setMargins(PAGE_PADDING_PX + itemsHeight, LauncherRenderer.SCREEN_DATA.bottomInset);
        _layout.onResize(width, height);
        _list.setContextMenu(createContextMenu(), _screenNavigator); // Context menu must be created when the size information is available
    }

    @Override
    public void resetState() {
        _list.resetState();
    }

    @Override
    public boolean handleGesture(Gesture gesture) {
        return _layout.handleGesture(gesture);
    }

    private ContextMenu<App> createContextMenu() {
        var menu = new ContextMenu<App>(() -> _settingsService.getCurrentTheme().contextMenu());
        var options = List.of(
                new MenuOption<>("Pin",
                        this::pinApp,
                        (a) -> a != null && !_tileService.isPinned(a),
                        menu,
                        () -> _settingsService.getCurrentTheme().contextMenu()),
                new MenuOption<>("Uninstall",
                        (a) -> {
                            if (a == null) return;
                            uninstallApp(a.packageName());
                        },
                        (a) -> a != null && !a.isSystemApp(),
                        menu,
                        () -> _settingsService.getCurrentTheme().contextMenu()));
        menu.addOptions(options);
        return menu;
    }

    private Stream<App> loadAppList() {
        var pm = _context.getPackageManager();
        var intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        var activities = pm.queryIntentActivities(intent, 0);

        return activities.stream().map(resolveInfo -> {
            var label = resolveInfo.loadLabel(pm).toString();
            var packageName = resolveInfo.activityInfo.packageName;
            var icon = resolveInfo.loadIcon(pm);
            var isSystemApp = (resolveInfo.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            var className = resolveInfo.activityInfo.name;
            var launchIntent = new Intent(Intent.ACTION_MAIN);
            launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            launchIntent.setComponent(new ComponentName(packageName, className));
            launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            return new App(label, packageName, className, icon, () -> _context.startActivity(launchIntent), isSystemApp);
        });
    }

    private List<ListItem<App>> createItems(List<App> apps) {
        return apps.stream().map(this::createItem)
                .collect(Collectors.toList());
    }

    private ListItem<App> createItem(App app) {
        var accentColor = _settingsService.getAccentColor().color();
        return new ListItem<>(app.name(), app.icon(), accentColor, app.action(), app, _settingsService::getCurrentTheme);
    }

    private void uninstallApp(String packageName) {
        var intent = new Intent(Intent.ACTION_DELETE);
        intent.setData(Uri.parse("package:" + packageName));
        _context.startActivity(intent);
        _searchBox.clearText();
    }

    private void pinApp(App app) {
        if (!_tileService.isPinned(app)) {
            _tileService.queuePinTile(app);
            resetScroll();
            _searchBox.clearText();
            _pageNavigator.previousPage();
        }
    }

    @Override
    public boolean isCatchingGestures() {
        return _list.isCatchingGestures() || !_searchBox.getText().isEmpty();
    }

    @Override
    public void dispose() {
        if (!_disposed) {
            _layout.dispose();
            _settingsService.unsubscribeFromAccentColorChange(this);
            _disposed = true;
        }
    }

    @Override
    public void changed(AccentColor changed) {
        _list.getItems().forEach(i -> i.setIconBgColor(changed.color()));
    }

    @Override
    public void onAppRemove(String packageName) {
        var items = _list.getItems().stream().filter(i -> i.getPayload().packageName().equals(packageName));
        items.forEach(i -> _list.removeItemByPayload(i.getPayload()));
    }

    @Override
    public void onAppInstall(App app) {
        var item = createItem(app);
        var items = _list.getItems();
        var insertIndex = 0;
        for (var i = 0; i < items.size(); i++) {
            if (app.name().compareToIgnoreCase(items.get(i).getPayload().name()) < 0) {
                insertIndex = i;
                break;
            }
            insertIndex = i + 1;
        }

        _list.addItem(insertIndex, item);
    }

    @Override
    public void onAppReplace(App app) {
        var item = _list.getItems().stream().filter(i -> i.getPayload().packageName().equals(app.packageName())).findFirst();
        item.ifPresent(i -> {
            i.setLabel(app.name());
            i.setIcon(app.icon());
            i.setOnTap(app.action());
            i.setPayload(app);
        });
    }

    @Override
    public void onBackPressed() {
        _list.handleBack();
        _searchBox.clearText();
    }
}
