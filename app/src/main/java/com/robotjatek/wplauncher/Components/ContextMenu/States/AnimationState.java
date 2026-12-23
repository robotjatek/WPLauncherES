package com.robotjatek.wplauncher.Components.ContextMenu.States;

import com.robotjatek.wplauncher.Components.ContextMenu.ContextMenu;
import com.robotjatek.wplauncher.Components.Size;
import com.robotjatek.wplauncher.IState;

public class AnimationState<TPayload> implements IState {

    private final ContextMenu<TPayload> _context;
    private final Size<Integer> _targetSize;
    private static final float DURATION = 250;
    private float _elapsed = 0f;
    private float _startHeight;

    public AnimationState(ContextMenu<TPayload> context, Size<Integer> targetSize) {
        _context = context;
        _targetSize = targetSize;
    }

    @Override
    public void enter() {
        _startHeight = _context.measure().height();
    }

    @Override
    public void exit() {
    }

    @Override
    public void update(float delta) {
        _elapsed += delta;
        if (_elapsed >= DURATION) {
            _context.setSize(_targetSize);
            _context.changeState(_context.IDLE_STATE());
            if (_targetSize.height() == 0) {
                _context.onClosed();
            }
        } else {
            var t = _elapsed / DURATION;
            var factor = 1 - (1 - t) * (1 - t) * (1 - t);
            var currentHeight = (int) (_startHeight + (_targetSize.height() - _startHeight) * factor);
            _context.setSize(new Size<>(_targetSize.width(), currentHeight));
        }
    }
}

