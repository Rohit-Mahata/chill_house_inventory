package com.rohit.sales_management;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "sale_records")
public class SaleRecord {
    @PrimaryKey(autoGenerate = true)
    private int id;
    private int itemId;
    private String itemName;
    private double quantity;
    private double priceAtTime;
    private long timestamp;

    public SaleRecord(int itemId, String itemName, double quantity, double priceAtTime, long timestamp) {
        this.itemId = itemId;
        this.itemName = itemName;
        this.quantity = quantity;
        this.priceAtTime = priceAtTime;
        this.timestamp = timestamp;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getItemId() { return itemId; }
    public String getItemName() { return itemName; }
    public double getQuantity() { return quantity; }
    public double getPriceAtTime() { return priceAtTime; }
    public long getTimestamp() { return timestamp; }

    public double getSalesValue() { return quantity * priceAtTime; }
}
