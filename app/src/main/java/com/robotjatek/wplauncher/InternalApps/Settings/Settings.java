package com.robotjatek.wplauncher.InternalApps.Settings;

import android.content.Context;
import android.content.Intent;

import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.Components.Spacer.Spacer;
import com.robotjatek.wplauncher.Gestures.Gesture;
import com.robotjatek.wplauncher.IScreen;
import com.robotjatek.wplauncher.InternalApps.Settings.SubPages.PermissionsScreen;
import com.robotjatek.wplauncher.Services.PermissionService;
import com.robotjatek.wplauncher.Services.ScreenNavigator.IScreenNavigator;
import com.robotjatek.wplauncher.Components.Label.Label;
import com.robotjatek.wplauncher.Components.Layouts.StackLayout.StackLayout;
import com.robotjatek.wplauncher.InternalApps.Settings.SubPages.AboutScreen;
import com.robotjatek.wplauncher.InternalApps.Settings.SubPages.CrashLogScreen;
import com.robotjatek.wplauncher.InternalApps.Settings.SubPages.DebugScreen;
import com.robotjatek.wplauncher.InternalApps.Settings.SubPages.ThemeScreen;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.Services.ScreenNavigator.ScreenNavigator;
import com.robotjatek.wplauncher.Services.SettingsService;
import com.robotjatek.wplauncher.Theme.ITheme;
import com.robotjatek.wplauncher.TileGrid.Position;

public class Settings implements IScreen {

    private boolean _disposed = false;
    private final IScreenNavigator _navigator;
    private final StackLayout _layout;
    private Size<Integer> _size = new Size<>(-1, -1);

    public Settings(ScreenNavigator navigator, SettingsService settings, PermissionService permissionService, Context context) {
        _navigator = navigator;
        _layout = new StackLayout(() -> settings.getCurrentTheme().layout());
        _layout.addChild(new Label("LAUNCHER SETTINGS", () -> settings.getCurrentTheme().label(ITheme.TextRole.TITLE)));
        _layout.addChild(new Spacer(0, 160));
        _layout.addChild(new Label("theme", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> navigator.push(new ThemeScreen(navigator, settings))));

        _layout.addChild(new Label("permissions", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> navigator.push(new PermissionsScreen(navigator, permissionService, settings, context))));

        _layout.addChild(new Label("crash log", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> navigator.push(new CrashLogScreen(navigator, context, settings))));

        _layout.addChild(new Label("debug", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> navigator.push(new DebugScreen(navigator, settings, context))));

        _layout.addChild(new Label("about", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> navigator.push(new AboutScreen(navigator, context, settings))));

        _layout.addChild(new Spacer(0, 80));

        _layout.addChild(new Label("system settings", () -> settings.getCurrentTheme().label(ITheme.TextRole.PAGE_LINK), -1,
                () -> {
                    var intent = new Intent(android.provider.Settings.ACTION_SETTINGS);
                    context.startActivity(intent);
                }));
    }

    @Override
    public void draw(float delta, float[] projMatrix, float[] view, QuadRenderer renderer) {
        _layout.draw(delta, projMatrix, view, renderer, Position.ZERO, _size);
    }

    @Override
    public void onBackPressed() {
        _navigator.pop();
    }

    @Override
    public void onResize(int width, int height) {
        _size = new Size<>(width, height);
        _layout.onResize(width, height);
    }

    @Override
    public boolean handleGesture(Gesture gesture) {
        return _layout.handleGesture(gesture);
    }

    @Override
    public void dispose() {
        if (!_disposed) {
            _layout.dispose();
            _disposed = true;
        }
    }
}
