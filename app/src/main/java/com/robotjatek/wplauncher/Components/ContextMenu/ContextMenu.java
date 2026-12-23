package com.robotjatek.wplauncher.Components.ContextMenu;

import android.opengl.Matrix;

import com.robotjatek.wplauncher.Components.ContextMenu.States.AnimationState;
import com.robotjatek.wplauncher.Components.ContextMenu.States.IdleState;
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
import com.robotjatek.wplauncher.IState;
import com.robotjatek.wplauncher.LauncherRenderer;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.Theme.ITheme;
import com.robotjatek.wplauncher.TileGrid.Position;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class ContextMenu<TPayload> implements UIElement {

    public IState IDLE_STATE() {
        return new IdleState();
    }

    public IState ANIMATION_STATE(Size<Integer> targetSize) {
        return new AnimationState<>(this, targetSize);
    }

    private IState _state = IDLE_STATE();

    public void changeState(IState state) {
        _state.exit();
        _state = state;
        _state.enter();
    }

    private static final int ITEM_HEIGHT_PX = 150; // TODO: make dp aware
    private final List<MenuOption<TPayload>> _items = new ArrayList<>();
    private final AbsoluteLayout _layout;
    private boolean _dirty = true;
    private TPayload _payload;
    private boolean _isOpen = false;
    private boolean _isClosing = false;
    private Runnable _onClose;
    private Size<Integer> _size = new Size<>(-1, -1);
    private final float[] _clipMatrix = new float[16];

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

    public Size<Integer> getOpenSize() {
        return new Size<>(LauncherRenderer.SCREEN_DATA.screenWidth, _items.size() * ITEM_HEIGHT_PX);
    }

    @Override
    public void draw(float delta, float[] proj, float[] view, IDrawContext<UIElement> drawContext, QuadRenderer renderer) {
        _state.update(delta);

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

        if (renderer != null && w > 0 && h > 0) {
            Matrix.setIdentityM(_clipMatrix, 0);
            Matrix.translateM(_clipMatrix, 0, x, y, 0);
            Matrix.scaleM(_clipMatrix, 0, w, h, 1);
            Matrix.multiplyMM(_clipMatrix, 0, view, 0, _clipMatrix, 0);
            renderer.clip(proj, _clipMatrix,
                    () -> _layout.draw(delta, proj, view, renderer, new Position<>(x, y), new Size<>(w, h)));
        }
    }

    @Override
    public Size<Integer> measure() {
        return _size;
    }

    public void setSize(Size<Integer> size) {
        if (!_size.equals(size)) {
            _size = size;
            if (_parentLayout != null) {
                _parentLayout.layout();
            }
            _dirty = true;
        }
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
        _isClosing = false;
        setSize(new Size<>(0, 0));
        _isOpen = true;
        _dirty = true;
        changeState(ANIMATION_STATE(getOpenSize()));
    }

    public void close() {
        close(true);
    }

    public void close(boolean animate) {
        if (!_isOpen || _isClosing) {
            return;
        }
        _items.forEach(MenuOption::resetVisualState);
        if (animate) {
            _isClosing = true;
            changeState(ANIMATION_STATE(new Size<>(getOpenSize().width(), 0)));
        } else {
            onClosed();
            changeState(IDLE_STATE());
        }
    }

    public void onClosed() {
        _isOpen = false;
        _isClosing = false;
        _payload = null;
        if (_onClose != null) {
            _onClose.run();
            _onClose = null;
        }
    }

    public void setOnClose(Runnable onClose) {
        _onClose = onClose;
    }

    public void addOptions(List<MenuOption<TPayload>> options) {
        _items.clear();
        _items.addAll(options);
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
