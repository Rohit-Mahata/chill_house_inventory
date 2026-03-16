package com.rohit.sales_management;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.rohit.sales_management.databinding.FragmentDashboardBinding;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class DashboardFragment extends Fragment {
    private FragmentDashboardBinding binding;
    private AppDatabase db;
    private static final String PREFS_NAME = "AppPrefs";
    private static final String SELECTED_DEPT_KEY = "selected_dept";
    private static final String VIEW_MODE_KEY = "view_mode";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = AppDatabase.getInstance(requireContext());
        updateDashboard();
    }

    public void updateDashboard() {
        if (binding == null) return;
        
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String viewMode = prefs.getString(VIEW_MODE_KEY, "General");
        String selectedDept = prefs.getString(SELECTED_DEPT_KEY, "Kitchen");
        
        new Thread(() -> {
            List<InventoryItem> items;
            if (viewMode.equals("General")) {
                items = db.inventoryDao().getAllItems();
            } else {
                items = db.inventoryDao().getItemsByDepartment(selectedDept);
            }
            
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (binding == null) return;
                    
                    int totalItems = items.size();
                    double totalSalesQty = 0;
                    double totalSaleValue = 0;
                    double remainingStock = 0;
                    double totalRemValue = 0;

                    for (InventoryItem item : items) {
                        totalSalesQty += item.getSales();
                        totalSaleValue += item.getSalesValue();
                        remainingStock += item.getRemainingStock();
                        totalRemValue += item.getRemainingStockValue();
                    }

                    binding.tvTotalItems.setText(String.valueOf(totalItems));
                    binding.tvTotalSales.setText(String.format(Locale.getDefault(), "%.1f", totalSalesQty));
                    binding.tvRemainingStock.setText(String.format(Locale.getDefault(), "%.1f", remainingStock));
                    binding.tvTotalSaleValue.setText(String.format(Locale.getDefault(), "Rs. %.2f", totalSaleValue));
                    binding.tvRemainingStockValue.setText(String.format(Locale.getDefault(), "Rs. %.2f", totalRemValue));

                    updateTopSellers(new ArrayList<>(items));
                });
            }
        }).start();
    }

    private void updateTopSellers(List<InventoryItem> items) {
        // Sort by sales quantity descending
        Collections.sort(items, (o1, o2) -> Double.compare(o2.getSales(), o1.getSales()));

        // Clear existing dynamic rows (keep headers)
        int childCount = binding.llTopSellers.getChildCount();
        if (childCount > 1) {
            binding.llTopSellers.removeViews(1, childCount - 1);
        }

        int count = Math.min(items.size(), 3);
        for (int i = 0; i < count; i++) {
            InventoryItem item = items.get(i);
            if (item.getSales() <= 0) continue; // Only show if there are sales

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(4, 8, 4, 8);

            TextView tvName = createTextView(item.getName(), 2, Color.WHITE, android.view.Gravity.START);
            TextView tvQty = createTextView(String.format(Locale.getDefault(), "%.1f", item.getSales()), 1, Color.WHITE, android.view.Gravity.CENTER);
            TextView tvRem = createTextView(String.format(Locale.getDefault(), "%.1f", item.getRemainingStock()), 1, Color.WHITE, android.view.Gravity.CENTER);
            TextView tvMoney = createTextView(String.format(Locale.getDefault(), "%.2f", item.getSalesValue()), 1.5f, getResources().getColor(R.color.bar_amber, null), android.view.Gravity.END);

            row.addView(tvName);
            row.addView(tvQty);
            row.addView(tvRem);
            row.addView(tvMoney);

            binding.llTopSellers.addView(row);
        }
    }

    private TextView createTextView(String text, float weight, int color, int gravity) {
        TextView tv = new TextView(requireContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        tv.setLayoutParams(params);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setGravity(gravity);
        tv.setTextSize(14);
        return tv;
    }

    @Override
    public void onResume() {
        super.onResume();
        updateDashboard();
    }
}
