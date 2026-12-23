package com.robotjatek.wplauncher.Components.ListView;

import android.opengl.Matrix;

import com.robotjatek.wplauncher.Components.Layouts.ILayout;
import com.robotjatek.wplauncher.Components.Layouts.StackLayout.StackLayout;
import com.robotjatek.wplauncher.Components.ListView.States.ContextMenuState;
import com.robotjatek.wplauncher.Components.ListView.States.IdleState;
import com.robotjatek.wplauncher.Components.ListView.States.ScrollState;
import com.robotjatek.wplauncher.Components.ContextMenu.ContextMenu;
import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.Components.UIElement;
import com.robotjatek.wplauncher.Gestures.Gesture;
import com.robotjatek.wplauncher.IDrawContext;
import com.robotjatek.wplauncher.IState;
import com.robotjatek.wplauncher.LauncherRenderer;
import com.robotjatek.wplauncher.QuadRenderer;
import com.robotjatek.wplauncher.ScrollController;
import com.robotjatek.wplauncher.Services.ScreenNavigator.IOverlay;
import com.robotjatek.wplauncher.Theme.ITheme;
import com.robotjatek.wplauncher.TileGrid.Position;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * A list that is embeddable to any layouts, with arbitrary size (if the said layout supports it)
 * @param <T> The type of the payload
 */
public class ListView<T> implements UIElement, IItemListContainer<T> {
    public static final int ITEM_HEIGHT_PX = 128;
    public static final int ITEM_GAP_PX = 5;
    private boolean _disposed = false;
    private boolean _dirty = true;
    private boolean _clipping = true;
    private final float[] _modelMatrix = new float[16];
    private final float[] _clipMatrix = new float[16];
    private final StackLayout _bgLayout;
    private final List<ListItem<T>> _allItems = Collections.synchronizedList(new ArrayList<>());
    private final List<ListItem<T>> _filteredItems = Collections.synchronizedList(new ArrayList<>());
    private Size<Integer> _size = new Size<>(-1, -1);
    private final ScrollController _scroll = new ScrollController();
    private IState _state = IDLE_STATE();
    private final ListItemDrawContext<T, ListView<T>> _itemDrawContext;
    private final Queue<Runnable> _commands = new ConcurrentLinkedQueue<>();
    private final int _padding;
    private int _topMargin;
    private int _bottomMargin;
    private ContextMenu<T> _contextMenu;
    private IOverlay _overlay;
    private ILayout _parent;

    public IState IDLE_STATE() {
        return new IdleState<>(this);
    }

    public IState SCROLL_STATE(float y) {
        return new ScrollState<>(this, y);
    }

    public IState CONTEXT_MENU_STATE(float x, float y) {
        return new ContextMenuState<>(this, x, y);
    }

    // TODO: dedicated Theme for listview
    public ListView(int topMargin, int bottomMargin, int padding, Supplier<ITheme> themeSupplier) {
        _topMargin = topMargin;
        _bottomMargin = bottomMargin;
        _padding = padding;
        _itemDrawContext = new ListItemDrawContext<>(padding, ITEM_HEIGHT_PX, ITEM_GAP_PX, this);
        _bgLayout = new StackLayout(() -> themeSupplier.get().layout());
    }

    @Override
    public void setParent(ILayout parent) {
        _parent = parent;
    }

    public int getPadding() {
        return _padding;
    }

    public void filter(String filter) {
        _commands.add(() -> {
            _filteredItems.clear();
            var filtered = _allItems.stream().filter(i -> i.getLabel().toLowerCase().contains(filter)).toList();
            _filteredItems.addAll(filtered);
            setScrollBounds();
            _dirty = true;
        });
    }

    @Override
    public void draw(float delta, float[] proj, float[] view, IDrawContext<UIElement> drawContext, QuadRenderer renderer) {
        executeCommands();
        _state.update(delta);

        var x = drawContext.xOf(this);
        var y = drawContext.yOf(this);
        var w = (int) drawContext.widthOf(this);
        var h = (int) drawContext.heightOf(this);

        if (_dirty) {
            _itemDrawContext.onResize(w);
            _allItems.forEach(ListItem::setDirty);
            _dirty = false;
        }

        Matrix.setIdentityM(_clipMatrix, 0);
        Matrix.translateM(_clipMatrix, 0, x, y, 0);
        Matrix.scaleM(_clipMatrix, 0, w, h, 1);
        Matrix.multiplyMM(_clipMatrix, 0, view, 0, _clipMatrix, 0);

        renderer.clipWhen(() -> _clipping, proj, _clipMatrix, () -> {
            _bgLayout.draw(delta, proj, view, renderer, new Position<>(x, y), new Size<>(w, h));

            Matrix.setIdentityM(_modelMatrix, 0);
            Matrix.translateM(_modelMatrix, 0, x, y + _scroll.getScrollOffset() + _padding, 0);
            Matrix.multiplyMM(_modelMatrix, 0, _modelMatrix, 0, view, 0);

            for (var item : _filteredItems) {
                // skip drawing items that are out of the view
                if (!_itemDrawContext.isVisible(item, y)) {
                    continue;
                }

                item.update(delta, _itemDrawContext);
                item.draw(delta, proj, _modelMatrix, _itemDrawContext, renderer);
            }
        });
    }

    public void setSize(Size<Integer> size) {
        if (_size.equals(size)) return;

        _size = size;
        _itemDrawContext.onResize(size.width());
        setScrollBounds();
        if (_parent != null) {
            _parent.layout();
        }
        _dirty = true;
    }

    @Override
    public Size<Integer> getSize() {
        return _size;
    }

    private void setScrollBounds() {
        var contentHeight = _filteredItems.size() * (ITEM_HEIGHT_PX + ITEM_GAP_PX) + _bottomMargin;
        var min = Math.min(0, _size.height() - (contentHeight + _topMargin + _bottomMargin));
        _scroll.setBounds(min, 0);
        _itemDrawContext.invalidateCache();
    }

    @Override
    public List<ListItem<T>> getItems() {
        return _allItems;
    }

    @Override
    public List<ListItem<T>> getVisibleItems() {
        return _filteredItems;
    }

    public void changeState(IState state) {
        _state.exit();
        _state = state;
        _state.enter();
    }

    public void addItem(int index, ListItem<T> item) {
        _commands.add(() -> {
            _allItems.add(index, item);
            item.setDirty();
            setScrollBounds();
        });
    }

    public void addItems(List<ListItem<T>> items) {
        _commands.add(() -> {
            _allItems.addAll(items);
            _allItems.forEach(ListItem::setDirty);
            _filteredItems.addAll(items);
            setScrollBounds();
        });
    }

    public void removeItemByPayload(T payload) {
        _commands.add(() -> {
            var item = _allItems.stream().filter(i -> i.getPayload().equals(payload)).findFirst();
            item.ifPresent(i -> {
                _allItems.remove(i);
                _filteredItems.remove(i);
                i.dispose();
            });
            setScrollBounds();
        });
    }

    @Override
    public Size<Integer> measure() {
        // explicitly sized
        if (_size.width() != -1 && _size.height() != -1) {
            return _size;
        }

        // No size was given: measure
        // Items are fixed sized as of now
        var height = (ITEM_HEIGHT_PX + ITEM_GAP_PX) * _allItems.size();
        var width = -1; // TODO: how to measure width? ask the parent? measure the elements?
        var size = new Size<>(width, height);
        if (!_size.equals(size)) {
            _size = size;
            if (_parent != null) {
                _parent.layout();
            }
        }
        setScrollBounds();
        return _size;
    }

    @Override
    public boolean handleGesture(Gesture gesture) {
        return _state.handleGesture(gesture);
    }

    public void setContextMenu(ContextMenu<T> menu, IOverlay overlay) {
        if (_contextMenu != null && _contextMenu != menu) {
            if (_overlay != null) {
                _overlay.removeAdorner(_contextMenu);
            }
            _contextMenu.dispose();
        }
        _contextMenu = menu;
        _overlay = overlay;
    }

    public boolean hasContextMenu() {
        return _contextMenu != null;
    }

    private boolean isContextMenuOpen() {
        return _contextMenu != null && _contextMenu.isOpen();
    }

    public boolean handleBack() {
        if (isContextMenuOpen()) {
            resetState();
            return true;
        }
        return false;
    }

    public ContextMenu<T> openContextMenu(ListItem<T> item) {
        if (_contextMenu != null && _overlay != null) {
            _contextMenu.setOnClose(() -> {
                if (_overlay != null) {
                    _overlay.removeAdorner(_contextMenu);
                }
            });
            _contextMenu.open(item.getPayload());
            var menuSize = _contextMenu.getOpenSize();
            var itemPos = _itemDrawContext.getPosInListSpace(item);
            var parentContext = _parent != null ? _parent.getContext() : null;
            var listY = parentContext != null ? parentContext.yOf(this) : 0f;
            var minY = (float) _padding;
            var maxY = (float) (measure().height() - _bottomMargin - menuSize.height() - LauncherRenderer.SCREEN_DATA.bottomInset);
            var menuY = Math.clamp(itemPos.y(), minY, Math.max(minY, maxY));
            _overlay.setAdornerAt(_contextMenu, new Position<>(0f, listY + menuY));
        }
        return _contextMenu;
    }

    public void closeContextMenu(boolean animate) {
        if (_contextMenu != null) {
            _contextMenu.close(animate);
        }
    }

    public void closeContextMenu() {
        closeContextMenu(true);
    }

    public boolean isCatchingGestures() {
        return _state.isCatchingGestures();
    }

    @Override
    public ScrollController getScroll() {
        return _scroll;
    }

    public void resetState() {
        if (!(_state instanceof IdleState<?>)) {
            changeState(IDLE_STATE());
        }
    }

    public void setMargins(int topMargin, int bottomMargin) {
        if (_topMargin != topMargin || _bottomMargin != bottomMargin) {
            _topMargin = topMargin;
            _bottomMargin = bottomMargin;
            setScrollBounds();
            _dirty = true;
        }
    }

    @Override
    public int getTopMargin() {
        return _topMargin;
    }

    public ListItemDrawContext<T, ListView<T>> getItemDrawContext() {
        return _itemDrawContext;
    }

    public void setClipping(boolean clipping) {
        _clipping = clipping;
    }

    private void executeCommands() {
        Runnable command;
        while ((command = _commands.poll()) != null) {
            command.run();
        }
    }

    @Override
    public void dispose() {
        if (!_disposed) {
            _allItems.forEach(ListItem::dispose);
            _disposed = true;
        }
    }
}
