package com.rohit.sales_management;

import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.rohit.sales_management.databinding.DialogReportPreviewBinding;
import com.rohit.sales_management.databinding.FragmentAnalyticsBinding;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AnalyticsFragment extends Fragment {
    private FragmentAnalyticsBinding binding;
    private AppDatabase db;
    private static final String PREFS_NAME = "AppPrefs";
    private static final String SELECTED_DEPT_KEY = "selected_dept";
    private static final String VIEW_MODE_KEY = "view_mode";
    private final int[] distinctColors = {
            Color.parseColor("#FFD700"), Color.parseColor("#FF8C00"), Color.parseColor("#FF4500"),
            Color.parseColor("#ADFF2F"), Color.parseColor("#00FF00"), Color.parseColor("#00CED1"),
            Color.parseColor("#1E90FF"), Color.parseColor("#9370DB"), Color.parseColor("#FF69B4"),
            Color.parseColor("#C0C0C0")
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentAnalyticsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        db = AppDatabase.getInstance(requireContext());
        setupButtons();
        setupCharts();
    }

    private String getSelectedDepartment() {
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(SELECTED_DEPT_KEY, "Kitchen");
    }

    private String getViewMode() {
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(VIEW_MODE_KEY, "General");
    }

    private void setupButtons() {
        binding.btnGenerateReport.setOnClickListener(v -> {
            String title = getViewMode().equals("General") ? "All Departments" : getSelectedDepartment();
            new AlertDialog.Builder(requireContext())
                    .setTitle("Select Report Type (" + title + ")")
                    .setItems(new String[]{"Daily Inventory Report", "Overall Inventory Report"}, (dialog, which) -> {
                        if (which == 0) showDatePicker();
                        else showSalesReportPreview(0);
                    })
                    .show();
        });

        binding.btnClearHistory.setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Clear History Data")
                    .setMessage("Are you sure you want to clear all sales history? Inventory stocks will remain.")
                    .setPositiveButton("Yes, Clear", (dialog, which) -> {
                        new Thread(() -> {
                            db.inventoryDao().deleteAllSales();
                            if (getActivity() != null) getActivity().runOnUiThread(() -> {
                                Toast.makeText(getContext(), "History cleared", Toast.LENGTH_SHORT).show();
                                setupCharts();
                            });
                        }).start();
                    })
                    .setNegativeButton("No", null)
                    .show();
        });
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            cal.set(year, month, dayOfMonth, 0, 0, 0);
            cal.set(Calendar.MILLISECOND, 0);
            showSalesReportPreview(cal.getTimeInMillis());
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showSalesReportPreview(long reportDate) {
        long start, end;
        if (reportDate == 0) {
            start = 0;
            end = Long.MAX_VALUE;
        } else {
            start = reportDate;
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(reportDate);
            cal.add(Calendar.DAY_OF_YEAR, 1);
            end = cal.getTimeInMillis();
        }

        String viewMode = getViewMode();
        String selectedDept = getSelectedDepartment();

        new Thread(() -> {
            List<SaleRecord> allSales = db.inventoryDao().getSalesByDate(start, end);
            List<InventoryItem> items;
            if (viewMode.equals("General")) {
                items = db.inventoryDao().getAllItems();
            } else {
                items = db.inventoryDao().getItemsByDepartment(selectedDept);
            }
            
            List<SaleRecord> filteredSales = new ArrayList<>();
            Set<Integer> itemIds = new HashSet<>();
            for (InventoryItem i : items) itemIds.add(i.getId());
            for (SaleRecord s : allSales) if (itemIds.contains(s.getItemId())) filteredSales.add(s);

            if (getActivity() == null) return;
            getActivity().runOnUiThread(() -> displayPreviewDialog(filteredSales, items, reportDate));
        }).start();
    }

    private void displayPreviewDialog(List<SaleRecord> sales, List<InventoryItem> items, long reportDate) {
        DialogReportPreviewBinding previewBinding = DialogReportPreviewBinding.inflate(getLayoutInflater());
        SharedPreferences prefs = requireContext().getSharedPreferences("ColumnPrefs", Context.MODE_PRIVATE);
        Set<String> hidden = prefs.getStringSet("hidden_columns", new HashSet<>());

        TableRow headerRow = new TableRow(getContext());
        headerRow.setBackgroundColor(Color.LTGRAY);
        headerRow.addView(createHeaderTextView("Item Name"));
        if (!hidden.contains("Price")) headerRow.addView(createHeaderTextView("Price"));
        if (!hidden.contains("Stock")) headerRow.addView(createHeaderTextView("Stock"));
        headerRow.addView(createHeaderTextView("Sold"));
        headerRow.addView(createHeaderTextView("Rem."));
        headerRow.addView(createHeaderTextView("Sale Val."));
        previewBinding.tablePreview.addView(headerRow);

        double totalSalesVal = 0;
        double totalRemVal = 0;

        for (InventoryItem item : items) {
            double itemSalesQty = 0;
            for (SaleRecord s : sales) {
                if (s.getItemId() == item.getId()) itemSalesQty += s.getQuantity();
            }

            TableRow row = new TableRow(getContext());
            row.addView(createTextView(item.getName(), false));
            if (!hidden.contains("Price")) row.addView(createTextView(String.format(Locale.getDefault(), "%.2f", item.getPrice()), true));
            if (!hidden.contains("Stock")) row.addView(createTextView(String.format(Locale.getDefault(), "%.1f", item.getStock()), true));
            row.addView(createTextView(String.format(Locale.getDefault(), "%.1f", itemSalesQty), true));
            row.addView(createTextView(String.format(Locale.getDefault(), "%.1f", item.getRemainingStock()), true));
            
            double itemSaleValue = itemSalesQty * item.getPrice();
            row.addView(createTextView(String.format(Locale.getDefault(), "%.2f", itemSaleValue), true));

            previewBinding.tablePreview.addView(row);
            totalSalesVal += itemSaleValue;
            totalRemVal += item.getRemainingStockValue();
        }

        previewBinding.tvGrandTotal.setText(String.format(Locale.getDefault(), "Total Sales: Rs. %.2f\nTotal Remaining Value: Rs. %.2f", totalSalesVal, totalRemVal));

        final double finalTotalSalesVal = totalSalesVal;
        final double finalTotalRemVal = totalRemVal;
        String titleSuffix = getViewMode().equals("General") ? "All Departments" : getSelectedDepartment();
        
        new AlertDialog.Builder(requireContext())
                .setTitle("Inventory Report Preview - " + titleSuffix)
                .setView(previewBinding.getRoot())
                .setPositiveButton("Download PDF", (dialog, which) -> generatePdfReport(sales, items, reportDate, finalTotalSalesVal, finalTotalRemVal, hidden))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView createHeaderTextView(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setPadding(8, 8, 8, 8);
        tv.setTextColor(Color.BLACK);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setGravity(android.view.Gravity.CENTER);
        return tv;
    }

    private TextView createTextView(String text, boolean center) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setPadding(8, 8, 8, 8);
        tv.setTextColor(Color.BLACK);
        if (center) tv.setGravity(android.view.Gravity.CENTER);
        return tv;
    }

    private void generatePdfReport(List<SaleRecord> sales, List<InventoryItem> items, long reportDate, double grandTotal, double totalRemValue, Set<String> hidden) {
        PdfDocument document = new PdfDocument();
        int pageWidth = 842; 
        int pageHeight = 595; 
        
        Paint paint = new Paint();
        Paint titlePaint = new Paint();
        titlePaint.setTextSize(18);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        
        Paint headerPaint = new Paint();
        headerPaint.setTextSize(12);
        headerPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        
        Paint dataPaint = new Paint();
        dataPaint.setTextSize(10);
        
        int yPos = 40;
        int xPos = 40;
        int rowHeight = 25;

        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
        String modeTitle = getViewMode().equals("General") ? "All Departments" : getSelectedDepartment();
        String title = (reportDate == 0 ? "Overall Inventory Report" : "Daily Inventory Report - " + sdf.format(new Date(reportDate))) + " (" + modeTitle + ")";
        canvas.drawText(title, xPos, yPos, titlePaint);
        yPos += 40;

        List<String> headers = new ArrayList<>();
        headers.add("Item Name");
        if (!hidden.contains("Price")) headers.add("Price");
        if (!hidden.contains("Stock")) headers.add("Stock");
        headers.add("Sold");
        headers.add("Rem.");
        headers.add("Sale Val.");

        int colWidth = (pageWidth - 80) / headers.size();

        for (int i = 0; i < headers.size(); i++) {
            canvas.drawText(headers.get(i), xPos + (i * colWidth), yPos, headerPaint);
        }
        yPos += 10;
        canvas.drawLine(xPos, yPos, pageWidth - 40, yPos, paint);
        yPos += 20;

        for (InventoryItem item : items) {
            if (yPos > pageHeight - 80) {
                document.finishPage(page);
                page = document.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1).create());
                canvas = page.getCanvas();
                yPos = 40;
                for (int i = 0; i < headers.size(); i++) canvas.drawText(headers.get(i), xPos + (i * colWidth), yPos, headerPaint);
                yPos += 10;
                canvas.drawLine(xPos, yPos, pageWidth - 40, yPos, paint);
                yPos += 20;
            }

            double itemSalesQty = 0;
            for (SaleRecord s : sales) if (s.getItemId() == item.getId()) itemSalesQty += s.getQuantity();

            int curX = xPos;
            canvas.drawText(item.getName(), curX, yPos, dataPaint); curX += colWidth;
            if (!hidden.contains("Price")) { canvas.drawText(String.format(Locale.getDefault(), "%.2f", item.getPrice()), curX, yPos, dataPaint); curX += colWidth; }
            if (!hidden.contains("Stock")) { canvas.drawText(String.format(Locale.getDefault(), "%.1f", item.getStock()), curX, yPos, dataPaint); curX += colWidth; }
            canvas.drawText(String.format(Locale.getDefault(), "%.1f", itemSalesQty), curX, yPos, dataPaint); curX += colWidth;
            canvas.drawText(String.format(Locale.getDefault(), "%.1f", item.getRemainingStock()), curX, yPos, dataPaint); curX += colWidth;
            canvas.drawText(String.format(Locale.getDefault(), "%.2f", itemSalesQty * item.getPrice()), curX, yPos, dataPaint);

            yPos += rowHeight;
        }

        yPos += 10;
        canvas.drawLine(xPos, yPos, pageWidth - 40, yPos, paint);
        yPos += 30;
        canvas.drawText(String.format(Locale.getDefault(), "Total Sales: Rs. %.2f", grandTotal), xPos, yPos, headerPaint);
        yPos += 20;
        canvas.drawText(String.format(Locale.getDefault(), "Total Remaining Value: Rs. %.2f", totalRemValue), xPos, yPos, headerPaint);

        document.finishPage(page);
        savePdf(document, "Inventory_Report_" + System.currentTimeMillis() + ".pdf");
    }

    private void savePdf(PdfDocument document, String fileName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = requireContext().getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                try (OutputStream os = requireContext().getContentResolver().openOutputStream(uri)) {
                    document.writeTo(os);
                    Toast.makeText(getContext(), "Report saved to Downloads", Toast.LENGTH_LONG).show();
                } catch (IOException e) { Toast.makeText(getContext(), "Error saving PDF", Toast.LENGTH_SHORT).show(); }
            }
        }
        document.close();
    }

    private void setupCharts() {
        String viewMode = getViewMode();
        String selectedDept = getSelectedDepartment();
        new Thread(() -> {
            List<InventoryItem> items;
            if (viewMode.equals("General")) {
                items = db.inventoryDao().getAllItems();
            } else {
                items = db.inventoryDao().getItemsByDepartment(selectedDept);
            }
            
            if (getActivity() == null || items.isEmpty()) {
                getActivity().runOnUiThread(() -> {
                    binding.barChartSales.clear();
                    binding.pieChartStock.clear();
                    binding.lineChartSales.clear();
                });
                return;
            }

            List<InventoryItem> topSales = new ArrayList<>(items);
            Collections.sort(topSales, (o1, o2) -> Double.compare(o2.getSalesValue(), o1.getSalesValue()));
            List<InventoryItem> top10Sales = topSales.subList(0, Math.min(10, topSales.size()));

            List<InventoryItem> topStock = new ArrayList<>(items);
            Collections.sort(topStock, (o1, o2) -> Double.compare(o2.getRemainingStockValue(), o1.getRemainingStockValue()));
            List<InventoryItem> top10Stock = topStock.subList(0, Math.min(10, topStock.size()));

            getActivity().runOnUiThread(() -> {
                setupBarChart(top10Sales);
                setupPieChart(top10Stock);
                setupLineChart(items);
            });
        }).start();
    }

    private void setupBarChart(List<InventoryItem> items) {
        ArrayList<BarEntry> entries = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();

        for (int i = 0; i < items.size(); i++) {
            InventoryItem item = items.get(i);
            entries.add(new BarEntry(i, (float) item.getSalesValue()));
            colors.add(distinctColors[i % distinctColors.length]);
            labels.add(item.getName());
        }

        BarDataSet set = new BarDataSet(entries, "Top Performing Items (by Sale Value)");
        set.setColors(colors);
        set.setDrawValues(true);
        set.setValueTextColor(Color.WHITE);
        set.setValueTextSize(10f);

        BarData data = new BarData(set);
        binding.barChartSales.setData(data);
        
        XAxis xAxis = binding.barChartSales.getXAxis();
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        xAxis.setLabelCount(labels.size());
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxis.setLabelRotationAngle(-45); // Better readability for long names

        Legend l = binding.barChartSales.getLegend();
        l.setEnabled(false); // Labels are already on XAxis

        configureChart(binding.barChartSales);
    }

    private void setupPieChart(List<InventoryItem> items) {
        ArrayList<PieEntry> entries = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            InventoryItem item = items.get(i);
            entries.add(new PieEntry((float) item.getRemainingStockValue(), item.getName()));
            colors.add(distinctColors[i % distinctColors.length]);
        }
        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(colors);
        set.setSliceSpace(2f);
        set.setValueTextColor(Color.WHITE);
        set.setValueTextSize(10f);
        set.setDrawValues(true);

        PieData data = new PieData(set);
        binding.pieChartStock.setData(data);
        binding.pieChartStock.setHoleColor(Color.TRANSPARENT);
        binding.pieChartStock.setDrawEntryLabels(false); 
        
        Legend l = binding.pieChartStock.getLegend();
        l.setEnabled(true);
        l.setTextColor(Color.WHITE);
        l.setWordWrapEnabled(true);
        l.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        l.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        l.setOrientation(Legend.LegendOrientation.HORIZONTAL);
        l.setDrawInside(false);

        binding.pieChartStock.getDescription().setEnabled(false);
        binding.pieChartStock.animateXY(1000, 1000);
        binding.pieChartStock.invalidate();
    }

    private void setupLineChart(List<InventoryItem> filteredItems) {
        new Thread(() -> {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
            long start = cal.getTimeInMillis();
            cal.add(Calendar.DAY_OF_YEAR, 1);
            
            List<SaleRecord> allSales = db.inventoryDao().getSalesByDate(start, cal.getTimeInMillis());
            
            Set<Integer> itemIds = new HashSet<>();
            for (InventoryItem i : filteredItems) itemIds.add(i.getId());

            if (getActivity() == null) return;
            getActivity().runOnUiThread(() -> {
                ArrayList<Entry> entries = new ArrayList<>();
                float[] hourly = new float[24];
                for (SaleRecord s : allSales) {
                    if (itemIds.contains(s.getItemId())) {
                        Calendar c = Calendar.getInstance(); c.setTimeInMillis(s.getTimestamp());
                        hourly[c.get(Calendar.HOUR_OF_DAY)] += (float) (s.getQuantity() * s.getPriceAtTime());
                    }
                }
                for (int i = 0; i < 24; i++) entries.add(new Entry(i, hourly[i]));
                
                LineDataSet set = new LineDataSet(entries, "Hourly Sales Trend (Rs)");
                set.setColor(distinctColors[0]);
                set.setCircleColor(distinctColors[0]);
                set.setLineWidth(2.5f);
                set.setCircleRadius(4f);
                set.setDrawCircleHole(true);
                set.setValueTextColor(Color.WHITE);
                set.setDrawFilled(true);
                set.setFillColor(distinctColors[0]);
                set.setFillAlpha(50);
                
                binding.lineChartSales.setData(new LineData(set));
                binding.lineChartSales.getXAxis().setValueFormatter(new ValueFormatter() {
                    @Override
                    public String getFormattedValue(float v) { return (int)v + ":00"; }
                });
                configureChart(binding.lineChartSales);
            });
        }).start();
    }

    private void configureChart(com.github.mikephil.charting.charts.Chart<?> chart) {
        chart.getXAxis().setTextColor(Color.WHITE);
        chart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        if (chart instanceof com.github.mikephil.charting.charts.BarLineChartBase) {
            ((com.github.mikephil.charting.charts.BarLineChartBase<?>) chart).getAxisLeft().setTextColor(Color.WHITE);
            ((com.github.mikephil.charting.charts.BarLineChartBase<?>) chart).getAxisRight().setEnabled(false);
            ((com.github.mikephil.charting.charts.BarLineChartBase<?>) chart).getAxisLeft().setGridColor(Color.parseColor("#33FFFFFF"));
            chart.getXAxis().setGridColor(Color.parseColor("#33FFFFFF"));
        }
        chart.getLegend().setTextColor(Color.WHITE);
        chart.getDescription().setEnabled(false);
        chart.animateY(1000);
        chart.invalidate();
    }

    @Override
    public void onResume() {
        super.onResume();
        setupCharts();
    }
}
