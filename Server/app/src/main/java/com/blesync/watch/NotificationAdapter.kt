package com.blesync.watch

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.blesync.watch.model.NotificationPayload

/**
 * RecyclerView adapter for displaying notifications
 */
class NotificationAdapter : ListAdapter<NotificationPayload, NotificationAdapter.NotificationViewHolder>(
    NotificationDiffCallback()
) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return NotificationViewHolder(view)
    }

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class NotificationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val appName: TextView = itemView.findViewById(R.id.appName)
        private val title: TextView = itemView.findViewById(R.id.title)
        private val text: TextView = itemView.findViewById(R.id.text)
        private val timestamp: TextView = itemView.findViewById(R.id.timestamp)

        fun bind(notification: NotificationPayload) {
            appName.text = notification.app
            title.text = notification.title
            text.text = notification.text
            timestamp.text = notification.getRelativeTime()
        }
    }

    class NotificationDiffCallback : DiffUtil.ItemCallback<NotificationPayload>() {
        override fun areItemsTheSame(
            oldItem: NotificationPayload,
            newItem: NotificationPayload
        ): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
            oldItem: NotificationPayload,
            newItem: NotificationPayload
        ): Boolean {
            return oldItem == newItem
        }
    }
}
