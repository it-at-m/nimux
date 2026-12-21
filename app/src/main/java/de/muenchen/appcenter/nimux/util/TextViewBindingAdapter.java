package de.muenchen.appcenter.nimux.util;

import android.content.res.Resources;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.databinding.BindingAdapter;

import de.muenchen.appcenter.nimux.R;
import de.muenchen.appcenter.nimux.model.NameColors;

public final class TextViewBindingAdapter {

    private TextViewBindingAdapter() {
    }

    @BindingAdapter("isBold")
    public static void setBold(TextView view, Boolean isBold) {
        if (view == null) {
            return;
        }
        if (isBold != null && isBold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            view.setTypeface(Typeface.DEFAULT);
        }
    }

    @BindingAdapter("premiumColor")
    public static void setColor(TextView view, NameColors nameColors) {
        if (view == null) {
            return;
        }
        TypedValue textColor = new TypedValue();
        Resources.Theme theme = view.getContext().getTheme();
        if (nameColors == null) {
            theme.resolveAttribute(com.google.android.material.R.attr.colorOnBackground, textColor, true);
        } else {
            switch (nameColors) {
                case DEFAULT:
                    theme.resolveAttribute(com.google.android.material.R.attr.colorOnBackground, textColor, true);
                    break;
                case PURPLE:
                    theme.resolveAttribute(R.attr.colorAmethyst, textColor, true);
                    break;
                case PINK:
                    theme.resolveAttribute(R.attr.colorMagenta, textColor, true);
                    break;
                case ORANGE:
                    theme.resolveAttribute(R.attr.colorOrange, textColor, true);
                    break;
                case BLUE:
                    theme.resolveAttribute(R.attr.colorCapri, textColor, true);
                    break;
                case CYAN:
                    theme.resolveAttribute(R.attr.colorSeagreen, textColor, true);
                    break;
                default:
                    theme.resolveAttribute(com.google.android.material.R.attr.colorOnBackground, textColor, true);
                    break;
            }
        }
        view.setTextColor(textColor.data);
    }
}
