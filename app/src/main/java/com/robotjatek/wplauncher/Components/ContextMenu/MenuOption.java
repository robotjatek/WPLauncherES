package com.robotjatek.wplauncher.Components.ContextMenu;

import com.robotjatek.wplauncher.Components.ITouchable;
import com.robotjatek.wplauncher.Components.Label.Label;
import com.robotjatek.wplauncher.Components.Layouts.AbsoluteLayout.AbsoluteLayout;
import com.robotjatek.wplauncher.Components.Layouts.ILayout;
import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.Components.TouchHandler;
import com.robotjatek.wplauncher.Components.UIElement;
import com.robotjatek.wplauncher.IDrawContext;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.Theme.ITheme;
import com.robotjatek.wplauncher.TileGrid.Position;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class MenuOption<TPayload> implements UIElement, ITouchable {

    private final TouchHandler _touchHandler = new TouchHandler(this);
    private boolean _disposed = false;
    private boolean _dirty = true;
    private final AbsoluteLayout _layout;
    private final Label _label;
    private ITheme.LabelStyle _labelStyle;
    private ITheme.LayoutStyle _layoutStyle;
    private final Consumer<TPayload> _action;
    private final Function<TPayload, Boolean> _isEnabled;
    private final Supplier<ITheme.ContextMenuStyle> _themeSupplier;
    private ITheme.ContextMenuStyle _currentTheme;
    private Size<Integer> _size = new Size<>(-1, -1);
    private ILayout _parentLayout;
    private TPayload _payload;
    private float _menuX = 0f;
    private float _menuY = 0f;
    private float _menuWidth = 0f;
    private float _menuHeight = 0f;

    public float menuX() {
        return _menuX;
    }

    public float menuY() {
        return _menuY;
    }

    public float menuWidth() {
        return _menuWidth;
    }

    public float menuHeight() {
        return _menuHeight;
    }

    public MenuOption(String label, Consumer<TPayload> action, Function<TPayload, Boolean> isEnabled, Supplier<ITheme.ContextMenuStyle> style) {
        _themeSupplier = style;
        _currentTheme = style.get();
        createInternalStyles();

        _action = action;
        _isEnabled = isEnabled;

        _layout = new AbsoluteLayout(() -> _layoutStyle);
        _label = new Label(label, () -> _labelStyle);
    }

    private void syncTheme() {
        var style = _themeSupplier.get();
        if (!style.equals(_currentTheme)) {
            _currentTheme = style;
            createInternalStyles();
        }
    }

    private void createInternalStyles() {
        _layoutStyle = new ITheme.LayoutStyle(_currentTheme.bgColor());
        _labelStyle = new ITheme.LabelStyle(_currentTheme.textSize(), _currentTheme.typeface(), _currentTheme.textColor(), 0);
    }

    @Override
    public Size<Integer> measure() {
        if (_size.width() != -1 && _size.height() != -1) {
            return _size;
        }

        return _layout.measure();
    }

    public TouchHandler getTouchHandler() {
        return _touchHandler;
    }

    // The payload of the item the menu was opened on, injected by the parent menu on open
    public void setPayload(TPayload payload) {
        _payload = payload;
    }

    public void resetVisualState() {
        _touchHandler.cancel();
        onRelease();
    }

    public void setSize(Size<Integer> size) {
        if (!_size.equals(size)) {
            _size = size;
            if (_parentLayout != null) {
                _parentLayout.layout();
            }
        }
        _dirty = true;
    }

    @Override
    public void setParent(ILayout parent) {
        _parentLayout = parent;
    }

    @Override
    public void onPress() {
        if (_isEnabled == null || _isEnabled.apply(_payload)) {
            _layout.setBgColor(_labelStyle.textColor());
            _label.setTextColor(_layoutStyle.bgColor());
            _dirty = true;
        }
    }

    @Override
    public void onRelease() {
        if (_isEnabled == null || _isEnabled.apply(_payload)) {
            // restore original colors
            _layout.setBgColor(null);
            _label.setTextColor(null);
            _dirty = true;
        }
    }

    @Override
    public void onAction() {
        if (_isEnabled == null || _isEnabled.apply(_payload)) {
            _action.accept(_payload);
        }
        if (_onAction != null) {
            _onAction.run();
        }
    }

    private Runnable _onAction;

    public void setOnAction(Runnable onAction) {
        _onAction = onAction;
    }

    @Override
    public void draw(float delta, float[] proj, float[] view, IDrawContext<UIElement> drawContext, QuadRenderer renderer) {
        _touchHandler.update(delta);

        var x = drawContext.xOf(this);
        var y = drawContext.yOf(this);
        var w = (int) drawContext.widthOf(this);
        var h = (int) drawContext.heightOf(this);

        syncTheme();
        if (_dirty) {
            _layout.onResize(w, h);
            _layout.removeChild(_label);
            _layout.addChild(_label, new Position<>(w * 0.05f, (h / 2f) - _label.measure().height() / 2f));
            _dirty = false;
        }

        _menuX = x;
        _menuY = y;
        _menuWidth = w;
        _menuHeight = h;

        _label.setMaxWidth(w);

        if (_isEnabled != null) {
            var enabled = _isEnabled.apply(_payload);
            _label.setTextColor(enabled ? _currentTheme.textColor() : _currentTheme.disabledTextColor());
        }

        _layout.draw(delta, proj, view, renderer, new Position<>(x, y), new Size<>(w, h));
    }

    @Override
    public void dispose() {
        if (!_disposed) {
            _layout.dispose();
            _disposed = true;
        }
    }
}