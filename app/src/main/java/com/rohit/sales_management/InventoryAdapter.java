package com.rohit.sales_management;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.rohit.sales_management.databinding.ItemInventoryBinding;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class InventoryAdapter extends RecyclerView.Adapter<InventoryAdapter.ViewHolder> {
    private List<InventoryItem> items = new ArrayList<>();
    private Set<String> hiddenColumns = new HashSet<>();
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(InventoryItem item);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<InventoryItem> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    public void setHiddenColumns(Set<String> hiddenColumns) {
        this.hiddenColumns = hiddenColumns;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemInventoryBinding binding = ItemInventoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        InventoryItem item = items.get(position);
        holder.binding.tvName.setText(item.getName());
        
        holder.binding.tvPrice.setText(String.format(Locale.getDefault(), "Rs. %.2f", item.getPrice()));
        holder.binding.tvPrice.setVisibility(hiddenColumns.contains("Price") ? View.GONE : View.VISIBLE);
        
        holder.binding.tvStock.setText(String.format(Locale.getDefault(), "%.1f", item.getStock()));
        holder.binding.tvStock.setVisibility(hiddenColumns.contains("Stock") ? View.GONE : View.VISIBLE);
        
        holder.binding.tvPurchasing.setText(String.format(Locale.getDefault(), "%.1f", item.getPurchasing()));
        holder.binding.tvPurchasing.setVisibility(hiddenColumns.contains("Purchasing") ? View.GONE : View.VISIBLE);
        
        holder.binding.tvSales.setText(String.format(Locale.getDefault(), "%.1f", item.getSales()));
        holder.binding.tvSales.setVisibility(hiddenColumns.contains("Sales") ? View.GONE : View.VISIBLE);

        holder.binding.tvSaleValue.setText(String.format(Locale.getDefault(), "Rs. %.2f", item.getSalesValue()));
        holder.binding.tvSaleValue.setVisibility(hiddenColumns.contains("Sale Value") ? View.GONE : View.VISIBLE);
        
        holder.binding.tvComplementary.setText(String.format(Locale.getDefault(), "%.1f", item.getComplementary()));
        holder.binding.tvComplementary.setVisibility(hiddenColumns.contains("Comp.") ? View.GONE : View.VISIBLE);
        
        holder.binding.tvRemaining.setText(String.format(Locale.getDefault(), "%.1f", item.getRemainingStock()));
        holder.binding.tvRemaining.setVisibility(hiddenColumns.contains("Rem.") ? View.GONE : View.VISIBLE);

        holder.binding.tvRemValue.setText(String.format(Locale.getDefault(), "Rs. %.2f", item.getRemainingStockValue()));
        holder.binding.tvRemValue.setVisibility(hiddenColumns.contains("Rem. Value") ? View.GONE : View.VISIBLE);

        holder.binding.containerExtraColumns.removeAllViews();
        float density = holder.itemView.getContext().getResources().getDisplayMetrics().density;
        int widthPx = (int) (80 * density);

        for (Map.Entry<String, String> entry : item.getExtraColumns().entrySet()) {
            if (!hiddenColumns.contains(entry.getKey())) {
                TextView tv = new TextView(holder.itemView.getContext());
                tv.setLayoutParams(new ViewGroup.LayoutParams(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT));
                tv.setText(entry.getValue());
                tv.setTextColor(android.graphics.Color.WHITE);
                tv.setGravity(android.view.Gravity.CENTER);
                holder.binding.containerExtraColumns.addView(tv);
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ItemInventoryBinding binding;
        ViewHolder(ItemInventoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
