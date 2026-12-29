package com.lycoris.loconautics.content.controls.panel;

// both sides
public interface PanelDriven {
    // a panel part bids a signal for this tick, the answer is the highest bid of this tick and the last
    float drive(float value);
}
