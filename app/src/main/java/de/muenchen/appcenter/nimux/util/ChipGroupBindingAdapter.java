package de.muenchen.appcenter.nimux.util;

import android.view.HapticFeedbackConstants;

import androidx.databinding.BindingAdapter;
import androidx.databinding.InverseBindingListener;
import androidx.databinding.InverseBindingMethod;
import androidx.databinding.InverseBindingMethods;

import com.google.android.material.chip.ChipGroup;

import timber.log.Timber;

@InverseBindingMethods({
        @InverseBindingMethod(
                type = ChipGroup.class,
                attribute = "android:checkedButton",
                method = "getCheckedChipId"
        )
})
public final class ChipGroupBindingAdapter {

    private ChipGroupBindingAdapter() {
    }

    @BindingAdapter("android:checkedButton")
    public static void setCheckedChip(ChipGroup view, int id) {
        if (view == null) {
            return;
        }
        if (id != view.getCheckedChipId()) {
            view.check(id);
        } else if (id != 0) {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
        }
        Timber.d("adapter new id: %d", id);
    }

    @BindingAdapter(
            value = {"android:onCheckedChanged", "android:checkedButtonAttrChanged"},
            requireAll = false
    )
    public static void setChipsListeners(
            ChipGroup view,
            ChipGroup.OnCheckedChangeListener listener,
            InverseBindingListener attrChange
    ) {
        if (view == null) {
            return;
        }
        if (attrChange == null) {
            view.setOnCheckedChangeListener(listener);
        } else {
            view.setOnCheckedChangeListener((group, checkedId) -> {
                attrChange.onChange();
                if (listener != null) {
                    listener.onCheckedChanged(group, checkedId);
                }
            });
        }
    }
}
