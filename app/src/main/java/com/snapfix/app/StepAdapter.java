package com.snapfix.app;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.List;

/** Feature 2: the tick-off checklist of fix steps. */
public class StepAdapter extends RecyclerView.Adapter<StepAdapter.VH> {

    public interface OnChanged { void onChanged(); }

    private final List<FixResult.Step> steps;
    private final boolean[] checked;
    private final OnChanged listener;

    public StepAdapter(List<FixResult.Step> steps, boolean[] checked, OnChanged listener) {
        this.steps = steps;
        this.checked = checked;
        this.listener = listener;
    }

    static class VH extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final CheckBox check;
        final TextView title, detail;
        VH(View v) {
            super(v);
            card = v.findViewById(R.id.stepCard);
            check = v.findViewById(R.id.stepCheck);
            title = v.findViewById(R.id.stepTitle);
            detail = v.findViewById(R.id.stepDetail);
        }
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_step, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        FixResult.Step s = steps.get(position);
        boolean done = checked[position];

        h.title.setText((position + 1) + ". " + s.title);
        h.detail.setText(s.detail);
        h.check.setChecked(done);

        if (done) h.title.setPaintFlags(h.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        else h.title.setPaintFlags(h.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        h.card.setAlpha(done ? 0.6f : 1f);
        h.card.setStrokeColor(ContextCompat.getColor(h.card.getContext(), done ? R.color.sev_low : R.color.outline));

        h.card.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            checked[pos] = !checked[pos];
            notifyItemChanged(pos);
            listener.onChanged();
        });
    }

    @Override public int getItemCount() { return steps.size(); }
}
