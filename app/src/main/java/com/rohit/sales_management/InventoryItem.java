package com.rohit.sales_management;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import androidx.room.TypeConverters;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity(tableName = "inventory_items")
@TypeConverters(Converters.class)
public class InventoryItem {
    @PrimaryKey(autoGenerate = true)
    private int id;
    
    private String name;
    private double stock;
    private double purchasing;
    private double sales;
    private double complementary;
    private double price;
    private String department;
    private Map<String, String> extraColumns;

    public InventoryItem(String name, double stock, double purchasing, double sales, double complementary, double price, String department) {
        this.name = name;
        this.stock = stock;
        this.purchasing = purchasing;
        this.sales = sales;
        this.complementary = complementary;
        this.price = price;
        this.department = department;
        this.extraColumns = new LinkedHashMap<>();
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name != null ? name : "Unknown Item"; }
    public void setName(String name) { this.name = name; }

    public double getStock() { return stock; }
    public void setStock(double stock) { this.stock = Math.max(0, stock); }

    public double getPurchasing() { return purchasing; }
    public void setPurchasing(double purchasing) { this.purchasing = Math.max(0, purchasing); }

    public double getSales() { return sales; }
    public void setSales(double sales) { this.sales = Math.max(0, sales); }

    public double getComplementary() { return complementary; }
    public void setComplementary(double complementary) { this.complementary = Math.max(0, complementary); }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = Math.max(0, price); }

    public String getDepartment() { return department != null ? department : "General"; }
    public void setDepartment(String department) { this.department = department; }

    public Map<String, String> getExtraColumns() { 
        if (extraColumns == null) extraColumns = new LinkedHashMap<>();
        return extraColumns; 
    }
    public void setExtraColumns(Map<String, String> extraColumns) { this.extraColumns = extraColumns; }

    // --- Core Verified Calculations ---

    public double getRemainingStock() {
        // Remaining = (Initial Stock + New Purchasing) - (Total Sold + Comp items)
        double remaining = (stock + purchasing) - (sales + complementary);
        return Math.max(0, remaining); // Prevent negative stock display
    }

    public double getSalesValue() {
        // Total money earned from sales
        return sales * price;
    }

    public double getRemainingStockValue() {
        // Estimated value of currently held stock
        return getRemainingStock() * price;
    }
    
    public double getTotalPhysicalStock() {
        // Total stock that entered the inventory
        return stock + purchasing;
    }
}
