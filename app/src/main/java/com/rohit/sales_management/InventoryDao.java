package com.rohit.sales_management;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface InventoryDao {
    @Query("SELECT * FROM inventory_items")
    List<InventoryItem> getAllItems();

    @Query("SELECT * FROM inventory_items WHERE department = :dept")
    List<InventoryItem> getItemsByDepartment(String dept);

    @Query("SELECT * FROM inventory_items WHERE name LIKE :searchQuery")
    List<InventoryItem> searchItems(String searchQuery);

    @Insert
    long insert(InventoryItem item);

    @Update
    void update(InventoryItem item);

    @Delete
    void delete(InventoryItem item);

    @Insert
    void insertSale(SaleRecord sale);

    @Query("SELECT * FROM sale_records WHERE timestamp >= :startOfDay AND timestamp < :endOfDay")
    List<SaleRecord> getSalesByDate(long startOfDay, long endOfDay);

    @Query("SELECT * FROM sale_records ORDER BY timestamp DESC")
    List<SaleRecord> getAllSales();

    @Query("DELETE FROM sale_records WHERE timestamp >= :start AND timestamp < :end")
    void deleteSalesByDate(long start, long end);
    
    @Query("DELETE FROM sale_records")
    void deleteAllSales();

    /**
     * Correct Reset Logic: 
     * Initial Stock for the new day = Remaining Stock of the previous day.
     * New purchasing, sales, and complementary counts start at 0.
     */
    @Query("UPDATE inventory_items SET stock = (stock + purchasing - sales - complementary), purchasing = 0, sales = 0, complementary = 0")
    void resetDailyInventory();
}
