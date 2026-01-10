package net.mbullington.michaelcraft.submods.resourcepacks.loader;

import com.google.gson.annotations.SerializedName;

/**
 * JSON model for resourcepack_load_order.json.
 *
 * Format:
 * {
 *   "loadOrder": ["pack1.zip", "pack2"]
 * }
 */
public class PackOrdering {

    @SerializedName("loadOrder")
    private String[] loadOrder = new String[0];

    public PackOrdering() {
    }

    public PackOrdering(String[] loadOrder) {
        this.loadOrder = loadOrder != null ? loadOrder : new String[0];
    }

    public String[] getLoadOrder() {
        return loadOrder != null ? loadOrder : new String[0];
    }

}
