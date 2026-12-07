/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.remoteviews.config

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.breezyweather.R

internal class WidgetCityOrderAdapter(
    private val list: RecyclerView,
    private val labelFor: (String) -> String,
    private val onOrderChanged: (List<String>) -> Unit,
) : RecyclerView.Adapter<WidgetCityOrderAdapter.CityHolder>() {
    private val locations = mutableListOf<String>()
    private var orderBeforeDrag = emptyList<String>()
    private val drag = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN,
        0
    ) {
        override fun isLongPressDragEnabled() = false

        override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
            super.onSelectedChanged(viewHolder, actionState)
            if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) orderBeforeDrag = locations.toList()
        }

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder,
        ): Boolean = move(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            if (orderBeforeDrag.isNotEmpty() && orderBeforeDrag != locations) commitOrder()
            orderBeforeDrag = emptyList()
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit
    })

    init {
        list.layoutManager = LinearLayoutManager(list.context)
        list.adapter = this
        drag.attachToRecyclerView(list)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun submitLocations(ids: List<String>) {
        locations.clear()
        locations.addAll(ids)
        notifyDataSetChanged()
    }

    override fun getItemCount() = locations.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CityHolder = CityHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.widget_config_city_row, parent, false)
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: CityHolder, position: Int) {
        holder.label.text = labelFor(locations[position])
        holder.handle.isVisible = locations.size > 1
        holder.handle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                drag.startDrag(holder)
                true
            } else {
                false
            }
        }

        holder.actions.forEach { ViewCompat.removeAccessibilityAction(holder.itemView, it) }
        holder.actions.clear()
        if (position > 0) addMoveAction(holder, R.string.widget_move_city_up, -1)
        if (position < locations.lastIndex) addMoveAction(holder, R.string.widget_move_city_down, 1)
    }

    private fun addMoveAction(holder: CityHolder, label: Int, direction: Int) {
        holder.actions += ViewCompat.addAccessibilityAction(holder.itemView, list.context.getString(label)) { _, _ ->
            val from = holder.bindingAdapterPosition
            if (move(from, from + direction)) {
                commitOrder()
                true
            } else {
                false
            }
        }
    }

    private fun move(from: Int, to: Int): Boolean {
        if (from !in locations.indices || to !in locations.indices || from == to) return false
        locations.add(to, locations.removeAt(from))
        notifyItemMoved(from, to)
        return true
    }

    private fun commitOrder() {
        onOrderChanged(locations.toList())
        notifyItemRangeChanged(0, itemCount)
    }

    internal class CityHolder(view: View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.widget_city_name)
        val handle: View = view.findViewById(R.id.widget_city_drag_handle)
        val actions = mutableListOf<Int>()
    }
}
