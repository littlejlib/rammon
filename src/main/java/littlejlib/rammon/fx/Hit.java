package littlejlib.rammon.fx;

import littlejlib.rammon.picture.Rect;

/// A place on a canvas that can be clicked: a block of a map, or a whole meter when `block` is null.
record Hit(Rect at, String meter, String block) {

    boolean has(double x, double y) { return x >= at.x() && x < at.x() + at.w() && y >= at.y() && y < at.y() + at.h(); }
}
