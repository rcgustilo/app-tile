package ph.apptiles.app;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import android.widget.GridLayout;

/**
 * A GridLayout that reports left/right swipes (change page) and pinches (change tile size)
 * while still letting its tiles be tapped and long-pressed.
 */
class SwipeGrid extends GridLayout {

    interface OnSwipe { void onSwipe(int direction); } // -1 = previous page, +1 = next page
    interface OnPinch { void onPinch(int delta); }     // -1 = bigger tiles, +1 = smaller tiles

    private final int slop;
    private final ScaleGestureDetector scaler;
    private float downX, downY, scale = 1f;
    private boolean swiping, pinching;
    OnSwipe swipeListener;
    OnPinch pinchListener;

    SwipeGrid(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScaleBegin(ScaleGestureDetector d) { scale = 1f; return true; }
            @Override public boolean onScale(ScaleGestureDetector d) {
                scale *= d.getScaleFactor();
                if (pinchListener == null) return true;
                if (scale > 1.3f) { scale = 1f; pinchListener.onPinch(-1); }      // spread fingers: bigger tiles
                else if (scale < 0.77f) { scale = 1f; pinchListener.onPinch(1); } // pinch in: smaller tiles
                return true;
            }
        });
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                swiping = false;
                pinching = false;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                pinching = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                scaler.onTouchEvent(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() > 1) return true;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop * 2 && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    swiping = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                break;
            default:
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scaler.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                pinching = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - downX;
                if (!pinching && swipeListener != null && Math.abs(dx) > slop * 4) {
                    swipeListener.onSwipe(dx < 0 ? 1 : -1);
                }
                swiping = false;
                pinching = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                swiping = false;
                pinching = false;
                return true;
            default:
                return true;
        }
    }
}
