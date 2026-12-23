package com.robotjatek.wplauncher.Components.ContextMenu;

import com.robotjatek.wplauncher.Components.Layouts.AbsoluteLayout.AbsoluteLayout;
import com.robotjatek.wplauncher.Components.Layouts.ILayout;
import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.Components.UIElement;
import com.robotjatek.wplauncher.Gestures.DownGesture;
import com.robotjatek.wplauncher.Gestures.Gesture;
import com.robotjatek.wplauncher.Gestures.MoveGesture;
import com.robotjatek.wplauncher.Gestures.TapGesture;
import com.robotjatek.wplauncher.Gestures.UpGesture;
import com.robotjatek.wplauncher.IDrawContext;
import com.robotjatek.wplauncher.LauncherRenderer;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.Theme.ITheme;
import com.robotjatek.wplauncher.TileGrid.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class ContextMenu<TPayload> implements UIElement {

    private static final int ITEM_HEIGHT_PX = 150; // TODO: make dp aware
    private final List<MenuOption<TPayload>> _items = new ArrayList<>();
    private final AbsoluteLayout _layout;
    private boolean _dirty = true;
    private TPayload _payload;
    private boolean _isOpen = false;
    private Size<Integer> _size = new Size<>(-1, -1);

    // TODO: open/closed size like in Dropdown
    // TODO: opening/closing state like in dropdown

    private boolean _disposed = false;
    private ILayout _parentLayout;
    private final Supplier<ITheme.ContextMenuStyle> _style;
    private ITheme.ContextMenuStyle _currentStyle;

    public ContextMenu(Supplier<ITheme.ContextMenuStyle> style) {
        _style = style;
        _currentStyle = style.get();
        _layout = new AbsoluteLayout(() -> new ITheme.LayoutStyle(_currentStyle.bgColor()));
    }

    private void syncTheme() {
        var style = _style.get();
        if (!style.equals(_currentStyle)){
            _currentStyle = style;
            _dirty = true;
        }
    }

    @Override
    public void draw(float delta, float[] proj, float[] view, IDrawContext<UIElement> drawContext, QuadRenderer renderer) {
        if (!_isOpen) {
            return;
        }

        var x = drawContext.xOf(this);
        var y = drawContext.yOf(this);
        var w = (int) drawContext.widthOf(this);
        var h = (int) drawContext.heightOf(this);

        syncTheme();
        if (_dirty) {
            _layout.onResize(w, h);
            _layout.removeAll();
            for (var i = 0; i < _items.size(); i++) {
                var item = _items.get(i);
                item.setSize(new Size<>(w, ITEM_HEIGHT_PX));
                item.setPayload(_payload);
                _layout.addChild(item, new Position<>(0f, (float) (i * ITEM_HEIGHT_PX)));
            }

            _dirty = false;
        }

        // TODO: animated open
        _layout.draw(delta, proj, view, renderer, new Position<>(x, y), new Size<>(w, h));
    }

    @Override
    public Size<Integer> measure() {
        return _size;
    }

    @Override
    public void setParent(ILayout parent) {
        _parentLayout = parent;
    }

    public boolean isOpen() {
        return _isOpen;
    }

    public void open(TPayload payload) {
        _payload = payload;
        _isOpen = true;
        _dirty = true;
        var _menuWidth = LauncherRenderer.SCREEN_DATA.screenWidth;
        _size = new Size<>(_menuWidth, _items.size() * ITEM_HEIGHT_PX);
    }

    public void close() {
        if (_isOpen) {
            _items.forEach(MenuOption::resetVisualState);
        }
        _isOpen = false;
        _payload = null;
    }

    public void addOptions(List<MenuOption<TPayload>> options) {
        _items.clear();
        for (var option : options) {
            option.setOnAction(this::close);
            _items.add(option);
        }
        _dirty = true;
        if (_parentLayout != null) {
            _parentLayout.layout();
        }
    }

    @Override
    public boolean handleGesture(Gesture gesture) {
        if (!_isOpen) {
            return false;
        }
        return gesture.dispatch(this);
    }

    @Override
    public boolean handleDown(DownGesture gesture) {
        var target = findOptionAt(gesture.getX(), gesture.getY());
        if (target != null) {
            target.getTouchHandler().onDown(gesture.getX(), gesture.getY());
            return true;
        }
        return false;
    }

    @Override
    public boolean handleUp(UpGesture gesture) {
        _items.forEach(o -> o.getTouchHandler().onUp());
        return true;
    }

    @Override
    public boolean handleMove(MoveGesture gesture) {
        _items.forEach(o -> o.getTouchHandler().onMove(gesture.getX(), gesture.getY()));
        return true;
    }

    @Override
    public boolean handleTap(TapGesture gesture) {
        return true;
    }

    private MenuOption<TPayload> findOptionAt(float x, float y) {
        if (!_isOpen) {
            return null;
        }
        return _items.stream()
                .filter(o -> x >= o.menuX() && x <= o.menuX() + o.menuWidth() &&
                        y >= o.menuY() && y <= o.menuY() + o.menuHeight())
                .findFirst()
                .orElse(null);
    }

    @Override
    public void dispose() {
        if (!_disposed) {
            _items.forEach(MenuOption::dispose);
            _items.clear();
            _layout.dispose();
            _disposed = true;
        }
    }
}
