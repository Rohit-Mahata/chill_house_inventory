package com.rohit.sales_management;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.rohit.sales_management.databinding.DialogAddItemBinding;
import com.rohit.sales_management.databinding.FragmentInventoryBinding;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class InventoryFragment extends Fragment {
    private FragmentInventoryBinding binding;
    private AppDatabase db;
    private InventoryAdapter adapter;
    private static final String PREFS_NAME = "AppPrefs";
    private static final String DEPTS_KEY = "departments";
    private static final String SELECTED_DEPT_KEY = "selected_dept";
    private static final String VIEW_MODE_KEY = "view_mode"; // "General" or "Specific"
    private static final String HIDDEN_COLUMNS_KEY = "hidden_columns";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentInventoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = AppDatabase.getInstance(requireContext());
        
        setupViewModeSpinner();
        setupDepartmentSpinner();
        setupRecyclerView();
        setupSearch();
        loadItems();
    }

    private void setupViewModeSpinner() {
        String[] modes = {"General", "Specific"};
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, modes);
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerViewMode.setAdapter(modeAdapter);

        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String currentMode = prefs.getString(VIEW_MODE_KEY, "General");
        binding.spinnerViewMode.setSelection(currentMode.equals("General") ? 0 : 1);

        binding.spinnerViewMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String mode = modes[position];
                prefs.edit().putString(VIEW_MODE_KEY, mode).apply();
                updateDeptsAvailability(mode);
                loadItems();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void updateDeptsAvailability(String mode) {
        if (mode.equals("General")) {
            binding.spinnerInventoryDept.setEnabled(false);
            binding.spinnerInventoryDept.setAlpha(0.5f);
        } else {
            binding.spinnerInventoryDept.setEnabled(true);
            binding.spinnerInventoryDept.setAlpha(1.0f);
        }
    }

    private void setupDepartmentSpinner() {
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> deptSet = prefs.getStringSet(DEPTS_KEY, new HashSet<>());
        List<String> realDepts = new ArrayList<>(deptSet);
        realDepts.remove("General");

        if (realDepts.isEmpty()) {
            realDepts.add("Kitchen"); // Default if none exist
        }

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, realDepts);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerInventoryDept.setAdapter(spinnerAdapter);

        String selected = prefs.getString(SELECTED_DEPT_KEY, realDepts.get(0));
        int pos = realDepts.indexOf(selected);
        binding.spinnerInventoryDept.setSelection(pos >= 0 ? pos : 0);

        binding.spinnerInventoryDept.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selectedDept = realDepts.get(position);
                prefs.edit().putString(SELECTED_DEPT_KEY, selectedDept).apply();
                if (binding.spinnerViewMode.getSelectedItem().toString().equals("Specific")) {
                    loadItems();
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        updateDeptsAvailability(prefs.getString(VIEW_MODE_KEY, "General"));
    }

    private void setupRecyclerView() {
        adapter = new InventoryAdapter();
        binding.rvInventory.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.rvInventory.setAdapter(adapter);

        adapter.setOnItemClickListener(this::showEditDialog);
    }

    private void setupSearch() {
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString();
                if (query.isEmpty()) {
                    loadItems();
                } else {
                    new Thread(() -> {
                        List<InventoryItem> items = db.inventoryDao().searchItems("%" + query + "%");
                        if (getActivity() != null) getActivity().runOnUiThread(() -> updateHeaderAndItems(items));
                    }).start();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    public void loadItems() {
        if (binding == null) return;
        String mode = binding.spinnerViewMode.getSelectedItem().toString();
        String dept = binding.spinnerInventoryDept.getSelectedItem().toString();
        
        new Thread(() -> {
            List<InventoryItem> items;
            if (mode.equals("General")) {
                items = db.inventoryDao().getAllItems();
            } else {
                items = db.inventoryDao().getItemsByDepartment(dept);
            }
            if (getActivity() != null) getActivity().runOnUiThread(() -> updateHeaderAndItems(items));
        }).start();
    }

    private void updateHeaderAndItems(List<InventoryItem> items) {
        if (binding == null) return;
        
        SharedPreferences prefs = requireContext().getSharedPreferences("ColumnPrefs", Context.MODE_PRIVATE);
        Set<String> hidden = prefs.getStringSet(HIDDEN_COLUMNS_KEY, new HashSet<>());
        
        binding.headerPrice.setVisibility(hidden.contains("Price") ? View.GONE : View.VISIBLE);
        binding.headerStock.setVisibility(hidden.contains("Stock") ? View.GONE : View.VISIBLE);
        binding.headerPurchasing.setVisibility(hidden.contains("Purchasing") ? View.GONE : View.VISIBLE);
        binding.headerSales.setVisibility(hidden.contains("Sales") ? View.GONE : View.VISIBLE);
        binding.headerSaleValue.setVisibility(hidden.contains("Sale Value") ? View.GONE : View.VISIBLE);
        binding.headerComplementary.setVisibility(hidden.contains("Comp.") ? View.GONE : View.VISIBLE);
        binding.headerRemaining.setVisibility(hidden.contains("Rem.") ? View.GONE : View.VISIBLE);
        binding.headerRemValue.setVisibility(hidden.contains("Rem. Value") ? View.GONE : View.VISIBLE);

        binding.headerExtraColumns.removeAllViews();
        if (!items.isEmpty()) {
            Map<String, String> extras = items.get(0).getExtraColumns();
            float density = getResources().getDisplayMetrics().density;
            int widthPx = (int) (80 * density);
            
            for (String colName : extras.keySet()) {
                if (!hidden.contains(colName)) {
                    TextView tv = new TextView(requireContext());
                    tv.setLayoutParams(new ViewGroup.LayoutParams(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT));
                    tv.setText(colName);
                    tv.setTextColor(android.graphics.Color.BLACK);
                    tv.setGravity(android.view.Gravity.CENTER);
                    tv.setTypeface(null, android.graphics.Typeface.BOLD);
                    binding.headerExtraColumns.addView(tv);
                }
            }
        }
        
        if (adapter != null) {
            adapter.setHiddenColumns(hidden);
            adapter.setItems(items);
        }
    }

    private void showEditDialog(InventoryItem item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        DialogAddItemBinding dialogBinding = DialogAddItemBinding.inflate(getLayoutInflater());
        
        dialogBinding.tvDialogTitle.setText("Update Item");
        dialogBinding.etName.setText(item.getName());
        dialogBinding.etPrice.setText(String.valueOf(item.getPrice()));
        dialogBinding.etStock.setText(String.valueOf(item.getStock()));
        dialogBinding.etPurchasing.setText(String.valueOf(item.getPurchasing()));
        dialogBinding.etSales.setText(String.valueOf(item.getSales()));
        dialogBinding.etComplementary.setText(String.valueOf(item.getComplementary()));

        for (Map.Entry<String, String> entry : item.getExtraColumns().entrySet()) {
            com.google.android.material.textfield.TextInputLayout layout = new com.google.android.material.textfield.TextInputLayout(requireContext(), null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
            layout.setHint(entry.getKey());
            layout.setBoxStrokeColor(getResources().getColor(R.color.bar_amber, null));
            layout.setHintTextColor(android.content.res.ColorStateList.valueOf(getResources().getColor(R.color.bar_gold, null)));
            layout.setPadding(0, 8, 0, 0);
            
            com.google.android.material.textfield.TextInputEditText editText = new com.google.android.material.textfield.TextInputEditText(layout.getContext());
            editText.setText(entry.getValue());
            editText.setTextColor(android.graphics.Color.WHITE);
            editText.setTag(entry.getKey()); 
            layout.addView(editText);
            
            dialogBinding.llExtraFields.addView(layout);
        }

        builder.setView(dialogBinding.getRoot())
                .setPositiveButton("Update", (dialog, which) -> {
                    item.setName(dialogBinding.etName.getText().toString());
                    item.setPrice(parseDouble(dialogBinding.etPrice.getText().toString()));
                    item.setStock(parseDouble(dialogBinding.etStock.getText().toString()));
                    item.setPurchasing(parseDouble(dialogBinding.etPurchasing.getText().toString()));
                    item.setSales(parseDouble(dialogBinding.etSales.getText().toString()));
                    item.setComplementary(parseDouble(dialogBinding.etComplementary.getText().toString()));
                    
                    for (int i = 0; i < dialogBinding.llExtraFields.getChildCount(); i++) {
                        View v = dialogBinding.llExtraFields.getChildAt(i);
                        if (v instanceof com.google.android.material.textfield.TextInputLayout) {
                            com.google.android.material.textfield.TextInputEditText et = (com.google.android.material.textfield.TextInputEditText) ((com.google.android.material.textfield.TextInputLayout) v).getEditText();
                            if (et != null && et.getTag() != null) {
                                item.getExtraColumns().put(et.getTag().toString(), et.getText().toString());
                            }
                        }
                    }
                    
                    new Thread(() -> {
                        db.inventoryDao().update(item);
                        if (getActivity() != null) getActivity().runOnUiThread(this::loadItems);
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private double parseDouble(String val) {
        try { return Double.parseDouble(val); } catch (Exception e) { return 0; }
    }

    public void refresh() {
        setupDepartmentSpinner(); // Refresh the department list
        loadItems();
    }
}
