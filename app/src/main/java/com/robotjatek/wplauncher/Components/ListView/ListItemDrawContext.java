package com.robotjatek.wplauncher.Components.ListView;

import com.robotjatek.wplauncher.IDrawContext;
import com.robotjatek.wplauncher.TileGrid.Position;

import java.util.HashMap;
import java.util.Map;

public class ListItemDrawContext<T, U extends IItemListContainer<T>> implements IDrawContext<ListItem<T>> {

    private final int PAGE_PADDING_PX;
    private final int ITEM_HEIGHT_PX;
    private final int ITEM_GAP_PX;
    private int _listWidth;
    private final U _itemContainer;
    private final Map<ListItem<T>, Integer> _yCache = new HashMap<>();

    public ListItemDrawContext(int padding, int itemHeight, int itemGap, U itemContainer) {
        PAGE_PADDING_PX = padding;
        ITEM_HEIGHT_PX = itemHeight;
        ITEM_GAP_PX = itemGap;
        _itemContainer = itemContainer;
    }

    public void onResize(int listWidth) {
        _listWidth = listWidth;
    }

    @Override
    public float xOf(ListItem<T> item) {
        return 0;
    }

    @Override
    public float yOf(ListItem<T> item) {
        return _yCache.computeIfAbsent(item, i -> {
            var index = _itemContainer.getVisibleItems().indexOf(i);
            if (index == -1) {
                throw new RuntimeException("List item not found");
            }
            return index * (ITEM_HEIGHT_PX + ITEM_GAP_PX);
        });
    }

    public Position<Float> getPosInListSpace(ListItem<T> item) {
        var scrollOffset = _itemContainer.getScroll().getScrollOffset();
        return new Position<>(xOf(item) + PAGE_PADDING_PX, yOf(item) + PAGE_PADDING_PX + scrollOffset);
    }

    @Override
    public float widthOf(ListItem<T> item) {
        return _listWidth - PAGE_PADDING_PX * 2;
    }

    @Override
    public float heightOf(ListItem<T> item) {
        return ITEM_HEIGHT_PX;
    }

    public boolean isVisible(ListItem<T> item, float listViewY) {
        var scrollOffset = _itemContainer.getScroll().getScrollOffset();
        var containerHeight = _itemContainer.getSize().height();
        var yPos = yOf(item);
        var itemHeight = heightOf(item);
        var topMargin = _itemContainer.getTopMargin();

        var itemTop = listViewY + scrollOffset + yPos;
        var itemBottom = itemTop + itemHeight + ITEM_GAP_PX;

        return itemBottom > -topMargin && itemTop < containerHeight;
    }

    public void invalidateCache() {
        _yCache.clear();
    }
}
