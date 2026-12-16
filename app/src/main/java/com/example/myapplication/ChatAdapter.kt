
package com.example.myapplication

import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(
    private val messages: MutableList<ChatMessage>
) : RecyclerView.Adapter<ChatAdapter.MessageViewHolder>() {

    class MessageViewHolder(val textView: TextView) :
        RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): MessageViewHolder {

        val textView = TextView(parent.context)

        val params = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(8, 8, 8, 8)
        textView.layoutParams = params
        textView.textSize = 16f
        textView.setPadding(24, 16, 24, 16)

        return MessageViewHolder(textView)
    }

    override fun onBindViewHolder(
        holder: MessageViewHolder,
        position: Int
    ) {
        val message = messages[position]

        holder.textView.text = message.message

        if (message.isUser) {
            holder.textView.setBackgroundColor(Color.rgb(220, 224, 242))
            holder.textView.setTextColor(Color.BLACK)
            holder.textView.gravity = Gravity.END
        } else {
            holder.textView.setBackgroundColor(Color.WHITE)
            holder.textView.setTextColor(Color.rgb(29, 47, 126))
            holder.textView.gravity = Gravity.START
        }

        holder.textView.setTypeface(null, Typeface.NORMAL)
    }

    override fun getItemCount(): Int = messages.size

    fun addMessage(message: ChatMessage) {
        messages.add(message)
        notifyItemInserted(messages.lastIndex)
    }
}
