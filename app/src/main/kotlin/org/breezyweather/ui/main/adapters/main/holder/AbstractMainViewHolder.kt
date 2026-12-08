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

package org.breezyweather.ui.main.adapters.main.holder

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.view.View
import androidx.annotation.CallSuper
import androidx.recyclerview.widget.RecyclerView
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Daily
import org.breezyweather.common.utils.helpers.AsyncHelper
import org.breezyweather.ui.main.utils.MainModuleUtils
import org.breezyweather.ui.theme.resource.providers.ResourceProvider

abstract class AbstractMainViewHolder(
    view: View,
) : RecyclerView.ViewHolder(view) {
    // Set by the selected-day adapter before binding. Home tiles use their usual live data.
    internal var forecastDay: Daily? = null
    protected lateinit var context: Context
    protected var provider: ResourceProvider? = null
    protected var itemAnimationEnabled = false
    protected var bindingRefreshedContent = false
        private set
    private var mInScreen = false
    private var inViewport = false
    private var mItemAnimator: Animator? = null
    private var mDelayController: AsyncHelper.Controller? = null

    @CallSuper
    open fun onBindView(
        context: Context,
        location: Location,
        provider: ResourceProvider,
        listAnimationEnabled: Boolean,
        itemAnimationEnabled: Boolean,
    ) {
        this.context = context
        this.provider = provider
        this.itemAnimationEnabled = itemAnimationEnabled
        if (!bindingRefreshedContent || mItemAnimator == null) {
            cancelEnterAnimation()
            mInScreen = false
            itemView.alpha = if (listAnimationEnabled) 0f else 1f
        } else if (mDelayController == null) {
            // Refresh the card contents while its existing fade finishes.
            mInScreen = false
        }
    }

    internal fun bindRefreshedContent(bind: () -> Unit) {
        bindingRefreshedContent = true
        try {
            bind()
        } finally {
            bindingRefreshedContent = false
        }
    }

    val top
        get() = itemView.top

    fun checkEnterScreen(
        host: RecyclerView,
        pendingAnimatorList: MutableList<Animator>,
        listAnimationEnabled: Boolean,
        flinging: Boolean,
        fadeOnReturn: Boolean,
    ): Boolean {
        if (!itemView.isLaidOut || top >= host.height || itemView.bottom <= 0) {
            leaveViewport()
            return false
        }
        val justBecameVisible = !inViewport
        inViewport = true
        val enteredContent = !mInScreen
        if (enteredContent) {
            mInScreen = true
            if (listAnimationEnabled) {
                executeEnterAnimator(pendingAnimatorList, flinging)
            } else {
                onEnterScreen()
            }
        }
        if (justBecameVisible && fadeOnReturn && mItemAnimator == null) {
            executeEnterAnimator(pendingAnimatorList, flinging, returning = true)
        }
        return enteredContent
    }

    private fun executeEnterAnimator(
        pendingAnimatorList: MutableList<Animator>,
        flinging: Boolean,
        returning: Boolean = false,
    ) {
        val startingAlpha = if (returning) 0.55f else 0f
        itemView.alpha = startingAlpha
        val animator = if (flinging || returning) {
            ObjectAnimator.ofFloat(itemView, View.ALPHA, startingAlpha, 1f).setDuration(160)
        } else {
            getEnterAnimator(pendingAnimatorList)
        }
        mItemAnimator = animator
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                pendingAnimatorList.remove(animation)
                if (mItemAnimator !== animation) return
                mItemAnimator = null
                mDelayController?.let {
                    it.cancel()
                    mDelayController = null
                    onEnterScreen()
                }
            }
        })
        if (!returning) {
            pendingAnimatorList.add(animator)
            mDelayController = AsyncHelper.delayRunOnUI({
                if (mItemAnimator === animator) {
                    mDelayController = null
                    pendingAnimatorList.remove(animator)
                    onEnterScreen()
                }
            }, animator.startDelay)
        }
        animator.start()
    }

    protected open fun getEnterAnimator(pendingAnimatorList: List<Animator>): Animator {
        return MainModuleUtils.getEnterAnimator(itemView, pendingAnimatorList.size)
    }

    @CallSuper
    open fun onEnterScreen() {
        // Tile contents can start animating while the surrounding card is still fading in.
        if (mItemAnimator == null) itemView.alpha = 1f
    }

    internal fun leaveViewport() {
        inViewport = false
        cancelEnterAnimation()
    }

    internal fun cancelEnterAnimation() {
        val animator = mItemAnimator ?: return
        mItemAnimator = null
        mDelayController?.let {
            it.cancel()
            mDelayController = null
            // The content can still run its entry callback when the tile becomes visible again.
            mInScreen = false
        }
        animator.cancel()
        itemView.alpha = 1f
        itemView.translationY = 0f
        itemView.scaleX = 1f
        itemView.scaleY = 1f
    }

    open fun onRecycleView() {
        leaveViewport()
    }
}
