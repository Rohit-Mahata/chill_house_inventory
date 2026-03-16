package com.rohit.sales_management;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.rohit.sales_management.databinding.ActivityMainBinding;
import com.rohit.sales_management.databinding.DialogAddItemBinding;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.rendering.PDFRenderer;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private AppDatabase db;
    private static final String PREFS_NAME = "AppPrefs";
    private static final String DEPTS_KEY = "departments";
    private static final String SELECTED_DEPT_KEY = "selected_dept";
    private static final String VIEW_MODE_KEY = "view_mode";
    private static final String LAST_RESET_KEY = "last_reset_date";
    private static final List<String> DEFAULT_COLUMNS = Arrays.asList("Price", "Stock", "Purchasing", "Sales", "Comp.", "Rem.");

    private List<String> realDepartments;
    private String selectedDepartment;
    private int markOffset = 0;

    private final ActivityResultLauncher<Intent> importLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        processPdf(uri);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);
        db = AppDatabase.getInstance(this);

        checkDailyReset();
        setupDepartments();
        setupBottomNavigation();
        setupFab();

        if (savedInstanceState == null) {
            loadFragment(new DashboardFragment());
        }
    }

    private void checkDailyReset() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String lastReset = prefs.getString(LAST_RESET_KEY, "");
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());

        if (!today.equals(lastReset)) {
            new Thread(() -> {
                db.inventoryDao().resetDailyInventory();
                prefs.edit().putString(LAST_RESET_KEY, today).apply();
            }).start();
        }
    }

    private void setupDepartments() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> deptSet = new HashSet<>(prefs.getStringSet(DEPTS_KEY, new HashSet<>()));
        
        if (deptSet.isEmpty()) {
            deptSet.add("Bar");
            deptSet.add("Kitchen");
            prefs.edit().putStringSet(DEPTS_KEY, deptSet).apply();
        }

        realDepartments = new ArrayList<>(deptSet);
        realDepartments.remove("General"); 
        
        selectedDepartment = prefs.getString(SELECTED_DEPT_KEY, "Kitchen");
        if (realDepartments.isEmpty()) {
            realDepartments.add("Kitchen");
            saveDepartments();
        }
        if (!realDepartments.contains(selectedDepartment)) {
            selectedDepartment = realDepartments.get(0);
        }
        
        migrateGeneralItems();
    }

    private void migrateGeneralItems() {
        if (!realDepartments.isEmpty()) {
            new Thread(() -> {
                List<InventoryItem> generalItems = db.inventoryDao().getItemsByDepartment("General");
                if (!generalItems.isEmpty()) {
                    String firstRealDept = realDepartments.get(0);
                    for (InventoryItem item : generalItems) {
                        item.setDepartment(firstRealDept);
                        db.inventoryDao().update(item);
                    }
                    runOnUiThread(this::refreshCurrentFragment);
                }
            }).start();
        }
    }

    private void refreshSelectedDepartment() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> deptSet = new HashSet<>(prefs.getStringSet(DEPTS_KEY, new HashSet<>()));
        realDepartments = new ArrayList<>(deptSet);
        realDepartments.remove("General");
        
        selectedDepartment = prefs.getString(SELECTED_DEPT_KEY, realDepartments.isEmpty() ? "Kitchen" : realDepartments.get(0));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        refreshSelectedDepartment();
        int id = item.getItemId();
        if (id == R.id.action_delete_item) {
            showDeleteItemDialog();
            return true;
        } else if (id == R.id.action_add_department) {
            showAddDepartmentDialog();
            return true;
        } else if (id == R.id.action_delete_department) {
            showDeleteDepartmentDialog();
            return true;
        } else if (id == R.id.action_add_column) {
            showAddColumnDialog();
            return true;
        } else if (id == R.id.action_delete_column) {
            showDeleteColumnDialog();
            return true;
        } else if (id == R.id.action_view_history) {
            loadFragment(new AnalyticsFragment());
            binding.bottomNavigation.setSelectedItemId(R.id.nav_analytics);
            return true;
        } else if (id == R.id.action_import_data) {
            openFilePicker();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAddDepartmentDialog() {
        EditText input = new EditText(this);
        input.setHint("Department Name");
        new AlertDialog.Builder(this)
                .setTitle("Add Department")
                .setView(input)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty() && !name.equalsIgnoreCase("General") && !realDepartments.contains(name)) {
                        realDepartments.add(name);
                        saveDepartments();
                        migrateGeneralItems(); 
                        refreshCurrentFragment();
                    } else if (name.equalsIgnoreCase("General")) {
                        Toast.makeText(this, "'General' is reserved for universal view", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void showDeleteDepartmentDialog() {
        if (realDepartments.isEmpty()) {
            Toast.makeText(this, "No departments to delete", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] deptsArray = realDepartments.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Delete Department")
                .setItems(deptsArray, (dialog, which) -> {
                    String toDelete = realDepartments.get(which);
                    new AlertDialog.Builder(this)
                            .setMessage("Delete department '" + toDelete + "' and all its items?")
                            .setPositiveButton("Yes", (d, w) -> {
                                realDepartments.remove(which);
                                if (selectedDepartment.equals(toDelete)) {
                                    selectedDepartment = realDepartments.isEmpty() ? "Kitchen" : realDepartments.get(0);
                                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(SELECTED_DEPT_KEY, selectedDepartment).apply();
                                }
                                new Thread(() -> {
                                    List<InventoryItem> items = db.inventoryDao().getItemsByDepartment(toDelete);
                                    for (InventoryItem i : items) db.inventoryDao().delete(i);
                                    saveDepartments();
                                    runOnUiThread(this::refreshCurrentFragment);
                                }).start();
                            })
                            .setNegativeButton("No", null).show();
                }).show();
    }

    private void saveDepartments() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putStringSet(DEPTS_KEY, new HashSet<>(realDepartments)).apply();
    }

    private void showDeleteItemDialog() {
        new Thread(() -> {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String viewMode = prefs.getString(VIEW_MODE_KEY, "General");
            List<InventoryItem> items;
            if (viewMode.equals("General")) {
                items = db.inventoryDao().getAllItems();
            } else {
                items = db.inventoryDao().getItemsByDepartment(selectedDepartment);
            }
            
            if (items.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(this, "No items to delete", Toast.LENGTH_SHORT).show());
                return;
            }
            String[] names = new String[items.size()];
            boolean[] checked = new boolean[items.size()];
            for (int i = 0; i < items.size(); i++) names[i] = items.get(i).getName();

            markOffset = 0;

            runOnUiThread(() -> {
                LinearLayout header = new LinearLayout(this);
                header.setOrientation(LinearLayout.HORIZONTAL);
                header.setPadding(30, 30, 30, 30);
                header.setGravity(Gravity.CENTER);

                Button btnAll = new Button(this);
                btnAll.setText("Mark All");
                btnAll.setTextSize(12);
                btnAll.setBackgroundColor(Color.parseColor("#FFBF00"));
                btnAll.setTextColor(Color.BLACK);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                params.setMargins(10, 0, 10, 0);
                btnAll.setLayoutParams(params);

                Button btn10 = new Button(this);
                btn10.setText("Mark +10");
                btn10.setTextSize(12);
                btn10.setBackgroundColor(Color.parseColor("#FFBF00"));
                btn10.setTextColor(Color.BLACK);
                btn10.setLayoutParams(params);

                header.addView(btnAll);
                header.addView(btn10);

                AlertDialog dialog = new AlertDialog.Builder(this)
                        .setCustomTitle(header)
                        .setMultiChoiceItems(names, checked, (d, which, isChecked) -> {
                            checked[which] = isChecked;
                        })
                        .setPositiveButton("Delete", (d, which) -> {
                            List<InventoryItem> toDelete = new ArrayList<>();
                            for (int i = 0; i < checked.length; i++) {
                                if (checked[i]) toDelete.add(items.get(i));
                            }
                            if (toDelete.isEmpty()) return;
                            new Thread(() -> {
                                for (InventoryItem i : toDelete) db.inventoryDao().delete(i);
                                runOnUiThread(this::refreshCurrentFragment);
                            }).start();
                        })
                        .setNegativeButton("Cancel", null)
                        .create();

                dialog.show();
                ListView lv = dialog.getListView();

                btnAll.setOnClickListener(v -> {
                    for (int i = 0; i < checked.length; i++) {
                        checked[i] = true;
                        lv.setItemChecked(i, true);
                    }
                });

                btn10.setOnClickListener(v -> {
                    int end = Math.min(markOffset + 10, checked.length);
                    for (int i = markOffset; i < end; i++) {
                        checked[i] = true;
                        lv.setItemChecked(i, true);
                    }
                    markOffset = (end == checked.length) ? 0 : end;
                    lv.smoothScrollToPosition(end - 1);
                });
            });
        }).start();
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/pdf");
        importLauncher.launch(intent);
    }

    private void processPdf(Uri uri) {
        new Thread(() -> {
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) return;
                PDDocument document = PDDocument.load(is);
                PDFRenderer renderer = new PDFRenderer(document);
                List<InventoryItem> ocrItems = new ArrayList<>();
                int pages = document.getNumberOfPages();
                for (int i = 0; i < pages; i++) {
                    Bitmap bitmap = renderer.renderImageWithDPI(i, 300);
                    InputImage image = InputImage.fromBitmap(bitmap, 0);
                    final int pageIdx = i;
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                            .addOnSuccessListener(visionText -> {
                                ocrItems.addAll(parseVisionText(visionText));
                                if (pageIdx == pages - 1) showImportPreviewDialog(ocrItems);
                            });
                }
                document.close();
            } catch (Exception e) {
                Log.e("ImportPDF", "Error", e);
                runOnUiThread(() -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private List<InventoryItem> parseVisionText(Text visionText) {
        List<InventoryItem> items = new ArrayList<>();
        for (Text.TextBlock block : visionText.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                String lineText = line.getText().trim();
                if (lineText.length() < 3 || isHeader(lineText)) continue;
                String[] parts = lineText.split("\\s+");
                List<Double> nums = new ArrayList<>();
                StringBuilder nameBuilder = new StringBuilder();
                for (String p : parts) {
                    String clean = p.replaceAll("[^0-9.]", "");
                    if (!clean.isEmpty() && clean.matches("\\d*\\.?\\d+")) {
                        try { nums.add(Double.parseDouble(clean)); } catch (Exception e) { nameBuilder.append(p).append(" "); }
                    } else nameBuilder.append(p).append(" ");
                }
                String name = nameBuilder.toString().trim();
                if (!name.isEmpty() && nums.size() >= 1) {
                    double price = nums.get(nums.size() - 1);
                    double stock = nums.size() >= 2 ? nums.get(0) : 0;
                    if (!name.toLowerCase().contains("total") && !name.toLowerCase().equals("sn")) {
                        items.add(new InventoryItem(name, stock, 0, 0, 0, price, selectedDepartment));
                    }
                }
            }
        }
        return items;
    }

    private boolean isHeader(String val) {
        String lower = val.toLowerCase().trim().replace(" ", "");
        return lower.contains("itemname") || lower.contains("particular") || lower.contains("description") || 
               lower.contains("rate") || lower.contains("price") || lower.contains("qty") || lower.contains("stock");
    }

    private void showImportPreviewDialog(List<InventoryItem> items) {
        refreshSelectedDepartment();
        if (items.isEmpty()) {
            Toast.makeText(this, "No items detected in PDF", Toast.LENGTH_SHORT).show();
            return;
        }
        proceedWithImport(items, selectedDepartment);
    }

    private void proceedWithImport(List<InventoryItem> items, String targetDept) {
        View view = getLayoutInflater().inflate(R.layout.dialog_import_preview, null);
        TableLayout table = view.findViewById(R.id.table_import_preview);
        for (InventoryItem item : items) {
            TableRow row = new TableRow(this);
            TextView tvName = new TextView(this); tvName.setText(item.getName()); tvName.setTextColor(Color.WHITE); tvName.setPadding(8, 8, 8, 8); row.addView(tvName);
            TextView tvPrice = new TextView(this); tvPrice.setText(String.format("%.2f", item.getPrice())); tvPrice.setTextColor(Color.WHITE); tvPrice.setGravity(Gravity.CENTER); tvPrice.setPadding(8, 8, 8, 8); row.addView(tvPrice);
            TextView tvStock = new TextView(this); tvStock.setText(String.format("%.1f", item.getStock())); tvStock.setTextColor(Color.WHITE); tvStock.setGravity(Gravity.CENTER); tvStock.setPadding(8, 8, 8, 8); row.addView(tvStock);
            table.addView(row);
        }
        new AlertDialog.Builder(this).setTitle("Confirm Import to " + targetDept)
                .setView(view).setPositiveButton("Confirm", (dialog, which) -> new Thread(() -> {
                    for (InventoryItem item : items) {
                        item.setDepartment(targetDept);
                        db.inventoryDao().insert(item);
                    }
                    runOnUiThread(() -> { Toast.makeText(this, "Imported to " + targetDept, Toast.LENGTH_SHORT).show(); refreshCurrentFragment(); });
                }).start()).setNegativeButton("Cancel", null).show();
    }

    private void setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_dashboard) loadFragment(new DashboardFragment());
            else if (itemId == R.id.nav_inventory) loadFragment(new InventoryFragment());
            else if (itemId == R.id.nav_analytics) loadFragment(new AnalyticsFragment());
            return true;
        });
    }

    private void setupFab() {
        binding.fabAdd.setOnClickListener(v -> showAddItemDialog());
    }

    private void showAddItemDialog() {
        refreshSelectedDepartment();
        showAddItemDialogForDept(selectedDepartment);
    }

    private void showAddItemDialogForDept(String targetDept) {
        DialogAddItemBinding dialogBinding = DialogAddItemBinding.inflate(getLayoutInflater());
        new AlertDialog.Builder(this).setTitle("Add to " + targetDept).setView(dialogBinding.getRoot())
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = dialogBinding.etName.getText().toString();
                    double price = parseDoubleSafe(dialogBinding.etPrice.getText().toString());
                    double stock = parseDoubleSafe(dialogBinding.etStock.getText().toString());
                    double purchasing = parseDoubleSafe(dialogBinding.etPurchasing.getText().toString());
                    double sales = parseDoubleSafe(dialogBinding.etSales.getText().toString());
                    double complementary = parseDoubleSafe(dialogBinding.etComplementary.getText().toString());
                    
                    InventoryItem newItem = new InventoryItem(name, stock, purchasing, sales, complementary, price, targetDept);
                    new Thread(() -> { db.inventoryDao().insert(newItem); runOnUiThread(this::refreshCurrentFragment); }).start();
                }).setNegativeButton("Cancel", null).show();
    }

    private double parseDoubleSafe(String val) {
        try { return Double.parseDouble(val); } catch (Exception e) { return 0; }
    }

    private void showAddColumnDialog() {
        SharedPreferences prefs = getSharedPreferences("ColumnPrefs", Context.MODE_PRIVATE);
        Set<String> hidden = new HashSet<>(prefs.getStringSet("hidden_columns", new HashSet<>()));
        if (!hidden.isEmpty()) {
            String[] hiddenArray = hidden.toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("Restore or Add Column")
                .setItems(new String[]{"Restore Hidden Column", "Add New Column"}, (dialog, which) -> {
                    if (which == 0) showRestoreColumnDialog(hiddenArray);
                    else showAddNewColumnDialog();
                }).show();
        } else showAddNewColumnDialog();
    }

    private void showRestoreColumnDialog(String[] hiddenArray) {
        new AlertDialog.Builder(this).setTitle("Restore Column").setItems(hiddenArray, (dialog, which) -> {
            SharedPreferences prefs = getSharedPreferences("ColumnPrefs", Context.MODE_PRIVATE);
            Set<String> hidden = new HashSet<>(prefs.getStringSet("hidden_columns", new HashSet<>()));
            hidden.remove(hiddenArray[which]);
            prefs.edit().putStringSet("hidden_columns", hidden).apply();
            refreshCurrentFragment();
        }).show();
    }

    private void showAddNewColumnDialog() {
        EditText input = new EditText(this); input.setHint("Column Name");
        new AlertDialog.Builder(this).setTitle("Add Column").setView(input).setPositiveButton("Add", (dialog, which) -> {
            String colName = input.getText().toString().trim();
            if (!colName.isEmpty()) new Thread(() -> {
                List<InventoryItem> items = db.inventoryDao().getAllItems();
                for (InventoryItem i : items) { i.getExtraColumns().put(colName, ""); db.inventoryDao().update(i); }
                runOnUiThread(this::refreshCurrentFragment);
            }).start();
        }).setNegativeButton("Cancel", null).show();
    }

    private void showDeleteColumnDialog() {
        SharedPreferences prefs = getSharedPreferences("ColumnPrefs", Context.MODE_PRIVATE);
        Set<String> hidden = prefs.getStringSet("hidden_columns", new HashSet<>());
        List<String> visible = new ArrayList<>();
        for (String c : DEFAULT_COLUMNS) if (!hidden.contains(c)) visible.add(c);
        String[] colArray = visible.toArray(new String[0]);
        boolean[] checked = new boolean[colArray.length];
        new AlertDialog.Builder(this).setTitle("Hide/Delete Column").setMultiChoiceItems(colArray, checked, (dialog, which, isChecked) -> {
            Set<String> newHidden = new HashSet<>(prefs.getStringSet("hidden_columns", new HashSet<>()));
            newHidden.add(colArray[which]);
            prefs.edit().putStringSet("hidden_columns", newHidden).apply();
            refreshCurrentFragment();
        }).setPositiveButton("Done", null).show();
    }

    public String getSelectedDepartment() { return selectedDepartment; }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction().replace(R.id.fragment_container, fragment).commit();
    }

    private void refreshCurrentFragment() {
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (f instanceof DashboardFragment) ((DashboardFragment) f).updateDashboard();
        else if (f instanceof InventoryFragment) ((InventoryFragment) f).refresh();
        else if (f instanceof AnalyticsFragment) loadFragment(new AnalyticsFragment());
    }
}
