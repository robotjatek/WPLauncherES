package com.robotjatek.wplauncher.Components.ListView.States;

import com.robotjatek.wplauncher.Components.ListView.ListView;
import com.robotjatek.wplauncher.Components.ContextMenu.ContextMenu;
import com.robotjatek.wplauncher.Gestures.TapGesture;

public class ContextMenuState<T> extends BaseState<T> {
    private final float _x;
    private final float _y;
    private ContextMenu<T> _menu;

    public ContextMenuState(ListView<T> context, float x, float y) {
        super(context);
        _x = x;
        _y = y;
    }

    @Override
    public void update(float delta) {
        super.update(delta);
        if (_menu == null || !_menu.isOpen()) {
            _context.changeState(_context.IDLE_STATE());
        }
    }

    @Override
    public void enter() {
        super.enter();
        var tappedItem = getItemAt(_x, _y);
        tappedItem.ifPresentOrElse(i -> {
            _context.closeContextMenu();
            _menu = _context.openContextMenu(i);
        }, () -> _context.changeState(_context.IDLE_STATE()));
    }

    @Override
    public void exit() {
        super.exit();
        _context.closeContextMenu();
    }

    @Override
    public boolean handleTap(TapGesture gesture) {
        // A tap that reaches the list means the overlay (and the menu in it) did not hit the tap.
        // The old ContextMenu did exactly this: isTappedOn == false => close the menu.
        if (_menu != null && _menu.isOpen()) {
            _context.closeContextMenu();
        }
        return true;
    }

    @Override
    public boolean isCatchingGestures() {
        return true;
    }
}
