package com.app.hihlo.ui.HomeNew.adapter

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.MetricAffectingSpan
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.graphics.drawable.Animatable
//import android.view.animation.Animation
//import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.media3.common.Player
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.app.hihlo.R
import com.app.hihlo.databinding.AdapterNewUserPostBinding
import com.app.hihlo.model.home.response.MyStory
import com.app.hihlo.model.home.response.Post
import com.app.hihlo.model.home.response.Story
import com.app.hihlo.ui.signUpToHome.LoginResponse
import com.app.hihlo.preferences.LOGIN_DATA
import com.app.hihlo.preferences.Preferences
import com.app.hihlo.ui.home.fragment.HomeFragmentDirections
import com.app.hihlo.ui.reels.adapter.ReelAdapter.ReelViewHolder
import com.app.hihlo.utils.ExpandableTextViewHelper
import com.app.hihlo.utils.RTVariable
import com.app.hihlo.utils.TimeUtils
import com.app.hihlo.utils.createPinkProgressDrawable
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.gif.GifDrawable
import com.bumptech.glide.Priority
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.app.hihlo.utils.LikeButtonSparkleHelper
import com.google.android.material.tabs.TabLayoutMediator


class PostsAdapter(
    private val actionListener: PostActionListener? = null,
    private val onPostClick: ((Post) -> Unit)? = null,   // optional - keep only if needed
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_POST = 0
        private const val TYPE_LOADING = 1
    }

    init {
        setHasStableIds(true)
    }

    private var isLoadingFooter = false

    fun showLoadingFooter(show: Boolean) {
        if (isLoadingFooter != show) {
            isLoadingFooter = show
            if (show) {
                notifyItemInserted(differ.currentList.size)
            } else {
                notifyItemRemoved(differ.currentList.size)
            }
        }
    }

    // ─── DiffUtil so background-thread diff never blocks the main thread ──────
    private val differ = AsyncListDiffer(this, object : DiffUtil.ItemCallback<Post>() {
        override fun areItemsTheSame(old: Post, new: Post) = old.id == new.id
        override fun areContentsTheSame(old: Post, new: Post) =
            old.id == new.id &&
            old.likesCount == new.likesCount &&
            old.commentsCount == new.commentsCount &&
            old.isLiked == new.isLiked &&
            old.is_follow == new.is_follow
    })

    // Convenience alias so the rest of the adapter can still use postsList
    private val postsList: List<Post> get() = differ.currentList

    override fun getItemCount(): Int {
        return differ.currentList.size + if (isLoadingFooter) 1 else 0
    }

    override fun getItemViewType(position: Int): Int {
        return if (isLoadingFooter && position == differ.currentList.size) {
            TYPE_LOADING
        } else {
            TYPE_POST
        }
    }

    override fun getItemId(position: Int): Long {
        if (getItemViewType(position) == TYPE_LOADING) return -9999L
        return postsList.getOrNull(position)?.id?.toLong() ?: position.toLong()
    }

    enum class PostClickAction {
        LIKE,
        UNLIKE,
        OPTIONS_MENU,
        SHARE,
        COMMENT,
        POST_BODY,
        POST_PROFILE,
        POST_FOLLOW,
        POST_UNFOLLOW,
        GIFT,
        POST_PROFILE_NAME,
        TOWARDS_STORY,
        VIDEO_CLICK
    }

    var currentViewHolder: PostViewHolder? = null

    interface PostActionListener {
        fun onPostAction(post: Post, action: PostClickAction, position: Int, view: View)
    }

    private val my_storiesList: MutableList<MyStory> = mutableListOf()
    private val storiesList: MutableList<Story> = mutableListOf()

    fun getMyStoriesList(): List<MyStory> = my_storiesList.toList()
    fun getStoriesList(): List<Story> = storiesList.toList()

    fun setPosts(newPosts: List<Post>, my_story: List<MyStory>, stories_List: List<Story>) {
        isLoadingFooter = false
        my_storiesList.clear()
        storiesList.clear()
        my_storiesList.addAll(my_story)
        storiesList.addAll(stories_List)
        differ.submitList(newPosts.toList()) // ← background diff replaces notifyDataSetChanged
    }

    fun addPosts(morePosts: List<Post>, my_story: List<MyStory>, stories_List: List<Story>) {
        isLoadingFooter = false
        // Diff runs on background thread via AsyncListDiffer — no main-thread freeze
        val merged = differ.currentList.toMutableList().apply { addAll(morePosts) }
        my_storiesList.addAll(my_story)
        storiesList.addAll(stories_List)
        differ.submitList(merged)          // ← background diff, main-thread notify
    }

    fun updateStories(newStories: List<Story>) {
        storiesList.clear()
        storiesList.addAll(newStories)

        differ.currentList.forEachIndexed { index, post ->
            val hasStory = storiesList.any { it.user_id == post.user_id }
            if (hasStory) {
                notifyItemChanged(index, "STORY_UPDATE")
            }
        }
    }

    fun clearList() { differ.submitList(emptyList()) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_LOADING) {
            val frame = android.widget.FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (90f * resources.displayMetrics.density).toInt()
                )
            }
            val pb = android.widget.ProgressBar(parent.context).apply {
                val size = (36f * resources.displayMetrics.density).toInt()
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    size, size, android.view.Gravity.CENTER
                )
                indeterminateDrawable = context.createPinkProgressDrawable()
            }
            frame.addView(pb)
            LoadingViewHolder(frame)
        } else {
            val binding = AdapterNewUserPostBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            PostViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is PostViewHolder && position < postsList.size) {
            holder.bind(postsList[position])
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>, ) {
        if (holder is PostViewHolder && position < postsList.size) {
            if (payloads.isNotEmpty() && payloads.contains("STORY_UPDATE")) {
                holder.updateStoryUI(postsList[position])
            } else {
                holder.bind(postsList[position])
            }
        }
    }

    class LoadingViewHolder(view: View) : RecyclerView.ViewHolder(view)

    fun updateFollow(position: Int, isAlreadyFollowed: Int) {
        postsList[position].is_follow = isAlreadyFollowed
        notifyItemChanged(position)
    }

    fun updateCover(position: Int, isCover: String) {
        postsList[position].is_cover = isCover
        notifyItemChanged(position)
    }

    fun updateCommentCount(position: Int) {
        if (position in postsList.indices) {
            postsList[position].commentsCount = postsList[position].commentsCount?.plus(1)
            notifyItemChanged(position)
        }
    }

    fun Int.toPx(context: Context): Int {
        return (this * context.resources.displayMetrics.density).toInt()
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder is PostViewHolder) {
            holder.releasePlayer()
        }
        super.onViewRecycled(holder)
    }

    inner class PostViewHolder(private val binding: AdapterNewUserPostBinding) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.userImage.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                var user = Preferences.getCustomModelPreference<LoginResponse>(
                    binding.root.context,
                    LOGIN_DATA
                )?.payload?.username
                if (post.creatorDetail?.username == user) {
                    actionListener?.onPostAction(
                        post,
                        PostClickAction.POST_PROFILE,
                        adapterPosition,
                        binding.userImage
                    )
                } else {
                    if (post.creatorDetail?.isStoryUploaded == 1) {
                        actionListener?.onPostAction(
                            post,
                            PostClickAction.TOWARDS_STORY,
                            adapterPosition,
                            binding.userImage
                        )
                    } else {
                        actionListener?.onPostAction(
                            post,
                            PostClickAction.POST_PROFILE,
                            adapterPosition,
                            binding.userImage
                        )
                    }
                }
            }
            binding.userName.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                //var user = Preferences.getCustomModelPreference<LoginResponse>(binding.root.context, LOGIN_DATA)?.payload?.username
                actionListener?.onPostAction(
                    post,
                    PostClickAction.POST_PROFILE,
                    adapterPosition,
                    binding.userImage
                )
            }

            binding.likeImage.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                val currentIdx = binding.postViewPager.currentItem
                val urls = post.asset_url?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                post.selectedImageIndex = if (urls.size > 1) currentIdx else 0
                post.selectedImageUrl = if (urls.size > 1) urls.getOrNull(currentIdx) else urls.firstOrNull()
                val action = if (post.isLiked == 1) PostClickAction.UNLIKE else PostClickAction.LIKE
                if (post.isLiked == 1) {
                    post.isLiked = 2
                    if (post.likesCount != null) {
                        post.likesCount = post.likesCount?.minus(1)
                        binding.likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                    }
                    LikeButtonSparkleHelper.animateUnlike(binding.likeImage)
                } else {
                    post.isLiked = 1
                    if (post.likesCount != null) {
                        post.likesCount = post.likesCount?.plus(1)
                        binding.likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                    }
                    LikeButtonSparkleHelper.animateLike(binding.likeImage, binding.likeSparkleView)
                    showDoubleTapHeart()
                }
                actionListener?.onPostAction(post, action, adapterPosition, binding.likeImage)
            }
            binding.btnLike.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                val currentIdx = binding.postViewPager.currentItem
                val urls = post.asset_url?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                post.selectedImageIndex = if (urls.size > 1) currentIdx else 0
                post.selectedImageUrl = if (urls.size > 1) urls.getOrNull(currentIdx) else urls.firstOrNull()
                val action = if (post.isLiked == 1) PostClickAction.UNLIKE else PostClickAction.LIKE
                if (post.isLiked == 1) {
                    post.isLiked = 2
                    if (post.likesCount != null) {
                        post.likesCount = post.likesCount?.minus(1)
                        binding.likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                    }
                    LikeButtonSparkleHelper.animateUnlike(binding.likeImage)
                } else {
                    post.isLiked = 1
                    if (post.likesCount != null) {
                        post.likesCount = post.likesCount?.plus(1)
                        binding.likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                    }
                    LikeButtonSparkleHelper.animateLike(binding.likeImage, binding.likeSparkleView)
                    showDoubleTapHeart()
                }
                actionListener?.onPostAction(post, action, adapterPosition, binding.likeImage)
            }

            // ── Double-tap to Like/Unlike on the single post image ──────────────
            val singleImageGestureDetector = android.view.GestureDetector(
                binding.root.context,
                object : android.view.GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: android.view.MotionEvent): Boolean = true
                    override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                        toggleDoubleTapLike(e.x, e.y)
                        return true
                    }
//                    override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
//                        binding.postImage.performClick()
//                        return true
//                    }

                    override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
                        val position = bindingAdapterPosition
                        if (position == RecyclerView.NO_POSITION) return true

                        val post = postsList.getOrNull(position) ?: return true

                        if (post.asset_type?.uppercase() == "V") {
                            actionListener?.onPostAction(post, PostClickAction.VIDEO_CLICK, position, binding.postVideo)
                        } else {
                            binding.postImage.performClick()
                        }

                        return true
                    }

                }
            )

            binding.postImage.isClickable = true
            binding.postImage.isFocusable = true
            binding.postImage.setOnTouchListener { _, event ->
                singleImageGestureDetector.onTouchEvent(event)
            }

            binding.postVideo.setOnTouchListener { _, event ->
                singleImageGestureDetector.onTouchEvent(event)
            }

            binding.commentImage.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                RTVariable.POST_ID = post.id.toString()
                RTVariable.COMMENT_FROM = false
                actionListener?.onPostAction(
                    post,
                    PostClickAction.COMMENT,
                    adapterPosition,
                    binding.commentImage
                )
            }

            binding.btnComment.setOnClickListener {   // ← add this if not already clickable
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                RTVariable.POST_ID = post.id.toString()
                RTVariable.COMMENT_FROM = false
                actionListener?.onPostAction(
                    post,
                    PostClickAction.COMMENT,
                    adapterPosition,
                    binding.commentImage
                )
            }
            binding.shareImage.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                actionListener?.onPostAction(
                    post,
                    PostClickAction.SHARE,
                    adapterPosition,
                    binding.shareImage
                )
            }
            val followClickListener = View.OnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@OnClickListener
                if (post.is_follow != 1) {
                    actionListener?.onPostAction(
                        post,
                        PostClickAction.POST_FOLLOW,
                        adapterPosition,
                        binding.sideOptions
                    )
                } else {
                    actionListener?.onPostAction(
                        post,
                        PostClickAction.POST_UNFOLLOW,
                        adapterPosition,
                        binding.sideOptions
                    )
                }
            }
            binding.followButtonImage.setOnClickListener(followClickListener)
            binding.followButtonLayout.setOnClickListener(followClickListener)
            // Options menu / three dots / side options
            binding.sideOptions.setOnClickListener {    // ← assuming @+id/sideOptions exists
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                actionListener?.onPostAction(
                    post,
                    PostClickAction.OPTIONS_MENU,
                    adapterPosition,
                    binding.sideOptions
                )
            }
            binding.giftImage.setOnClickListener {
                val post = postsList.getOrNull(adapterPosition) ?: return@setOnClickListener
                actionListener?.onPostAction(
                    post,
                    PostClickAction.GIFT,
                    adapterPosition,
                    binding.sideOptions
                )
            }

            binding.videoMuteButton.setOnClickListener {
                val player = exoPlayer ?: return@setOnClickListener
                isVideoMuted = !isVideoMuted
                player.volume = if (isVideoMuted) 0f else 1f
                binding.videoMuteButton.setImageResource(
                    if (isVideoMuted) {
                        R.drawable.mute_icon
                    } else {
                        R.drawable.un_mute_icon
                    }
                )
            }
        }

        private var exoPlayer: androidx.media3.exoplayer.ExoPlayer? = null
        private var isVideoMuted = false
//        private var bufferingAnimation: Animation? = null

        private val bufferingHandler = android.os.Handler(
            android.os.Looper.getMainLooper()
        )

        private var bufferingRunnable: Runnable? = null

        private fun setupVideo(post: Post) {

            val videoUrl = post.asset_url
                ?.split(",")
                ?.firstOrNull()
                ?.trim()
                ?: return

            Log.d(
                "EXO_DEBUG",
                "CREATE PLAYER -> holder=${binding.root.hashCode()} " +
                        "adapterPosition=$adapterPosition " +
                        "url=$videoUrl"
            )

            exoPlayer?.release()
            exoPlayer = androidx.media3.exoplayer.ExoPlayer.Builder(binding.root.context).build()

            binding.postVideo.player = exoPlayer

            exoPlayer?.addListener(object : androidx.media3.common.Player.Listener {

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {

                        Player.STATE_BUFFERING -> {
                            // Show loading
                            showBufferingUI()
                        }

                        Player.STATE_READY -> {
                            // Hide loading
                            hideBufferingUI()
                        }

                        Player.STATE_ENDED -> {
                            // Hide loading
                            hideBufferingUI()
                        }

                        Player.STATE_IDLE -> {
                            hideBufferingUI()
                        }
                    }
                }
            })


            val mediaItem = androidx.media3.common.MediaItem.fromUri(videoUrl)

            exoPlayer?.setMediaItem(mediaItem)
            exoPlayer?.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            exoPlayer?.prepare()
            exoPlayer?.playWhenReady = false

            binding.videoMuteButton.visibility = View.VISIBLE
            binding.videoMuteButton.setImageResource(
                if (isVideoMuted) {
                    R.drawable.mute_icon
                } else {
                    R.drawable.un_mute_icon
                }
            )
        }

        fun playVideo() {
            exoPlayer?.play()
        }

        fun resumeVideo() {
            if (exoPlayer == null) {
                val post = getPost() ?: return
                setupVideo(post)
            }

            exoPlayer?.play()
        }


        fun pauseVideo() {
            exoPlayer?.pause()
        }

//        private fun showBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = Runnable {
//                if (exoPlayer?.playbackState == Player.STATE_BUFFERING) {
//                    binding.videoLoader.indeterminateDrawable =
//                        binding.root.context.createPinkProgressDrawable(42f)
//
//                    binding.videoLoader.visibility = View.VISIBLE
//                }
//            }
//
//            // Avoid flashing the loader during very short buffering events.
//            bufferingHandler.postDelayed(bufferingRunnable!!, 200L)
//        }



//        private fun showBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = Runnable {
//                if (exoPlayer?.playbackState == Player.STATE_BUFFERING) {
//                    val drawable =
//                        binding.root.context.createPinkProgressDrawable(42f)
//
//                    binding.videoLoader.indeterminateDrawable = drawable
//                    binding.videoLoader.visibility = View.VISIBLE
//
//                    (drawable as? android.graphics.drawable.Animatable)?.start()
//                }
//            }
//
//            bufferingHandler.postDelayed(bufferingRunnable!!, 200L)
//        }


//        private fun hideBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = null
//            binding.videoLoader.visibility = View.GONE
//        }


//        private fun showBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = Runnable {
//                if (exoPlayer?.playbackState == Player.STATE_BUFFERING) {
//                    binding.videoLoader.indeterminateDrawable =
//                        binding.videoLoader.context.createPinkProgressDrawable(42f)
//
//                    binding.videoLoader.visibility = View.VISIBLE
//                }
//            }
//
//            bufferingHandler.postDelayed(bufferingRunnable!!, 200L)
//        }
//
//        private fun hideBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = null
//            binding.videoLoader.visibility = View.GONE
//        }

//        private fun showBufferingUI() {
//            binding.videoLoader.indeterminateDrawable = binding.videoLoader.context.createPinkProgressDrawable(42f)
//            binding.videoLoader.visibility = View.VISIBLE
//        }

//        private fun showBufferingUI() {
//            val drawable = binding.videoLoader.context.createPinkProgressDrawable(42f)
//
//            binding.videoLoader.indeterminateDrawable = drawable
//            binding.videoLoader.visibility = View.VISIBLE
//
////            Log.d(
////                "HOME_LOADER_DEBUG",
////                "SHOW: visible=${binding.videoLoader.isShown}, " +
////                        "animatable=${drawable is Animatable}, " +
////                        "running=${(drawable as? Animatable)?.isRunning}"
////            )
//
//            Log.d(
//                "HOME_LOADER_DEBUG",
//                "loaderVisibility=${binding.videoLoader.visibility}, " +
//                        "shown=${binding.videoLoader.isShown}, " +
//                        "windowVisibility=${binding.videoLoader.windowVisibility}, " +
//                        "drawableVisible=${binding.videoLoader.indeterminateDrawable?.isVisible}, " +
//                        "animatorRunning=${(binding.videoLoader.indeterminateDrawable as? Animatable)?.isRunning}"
//            )
//        }

        private fun showBufferingUI() {
            binding.videoLoader.visibility = View.VISIBLE

            Glide.with(binding.root)
                .asGif()
                .load(R.drawable.spinner_gif)
                .into(binding.videoLoader)
        }

        private fun hideBufferingUI() {
            binding.videoLoader.visibility = View.GONE

            Glide.with(binding.root).clear(binding.videoLoader)
        }

//        private fun hideBufferingUI() {
//            Log.d("HOME_LOADER_DEBUG", "HIDE loader")
//            binding.videoLoader.visibility = View.GONE
//        }
//        private fun hideBufferingUI() {
//            binding.videoLoader.visibility = View.GONE
//        }

//        private fun showBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//
//            bufferingRunnable = Runnable {
//                // Make sure the player is still buffering
//                if (exoPlayer?.playbackState == androidx.media3.common.Player.STATE_BUFFERING) {
//                    if (bufferingAnimation == null) {
//                        bufferingAnimation = AnimationUtils.loadAnimation(
//                            binding.root.context,
//                            R.anim.buffering_breathe
//                        )
//                    }
//
//                    binding.videoBufferingContainer.visibility = View.VISIBLE
//
//                    binding.videoBufferingSparkle.clearAnimation()
//                    binding.videoBufferingSparkle.startAnimation(bufferingAnimation)
//                }
//            }
//
//            // Don't show the UI for very short buffering events
//            bufferingHandler.postDelayed(bufferingRunnable!!, 200L)
//        }
//
//        private fun hideBufferingUI() {
//            bufferingRunnable?.let {
//                bufferingHandler.removeCallbacks(it)
//            }
//            bufferingRunnable = null
//            binding.videoBufferingSparkle.clearAnimation()
//            binding.videoBufferingContainer.visibility = View.GONE
//        }

        fun releasePlayer() {
            hideBufferingUI()

            Log.d(
                "EXO_DEBUG",
                "RELEASE PLAYER -> holder=${binding.root.hashCode()} " +
                        "adapterPosition=$adapterPosition"
            )

            exoPlayer?.release()
            exoPlayer = null
            binding.postVideo.player = null
        }

        fun getPost(): Post? {
            return postsList.getOrNull(bindingAdapterPosition)
        }

//        private fun setupVideo(post: Post) {
//            val videoUrl = post.asset_url
//                ?.split(",")
//                ?.firstOrNull()
//                ?.trim()
//                ?: return
//
//            val player = androidx.media3.exoplayer.ExoPlayer.Builder(binding.root.context).build()
//            binding.postVideo.player = player
//            val mediaItem = androidx.media3.common.MediaItem.fromUri(videoUrl)
//            player.setMediaItem(mediaItem)
//            player.prepare()
//
//            player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
//            player.playWhenReady = true
//        }

        fun toggleDoubleTapLike(tapX: Float = -1f, tapY: Float = -1f) {
            val post = postsList.getOrNull(adapterPosition) ?: return
            val currentIdx = binding.postViewPager.currentItem
            val urls = post.asset_url?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            post.selectedImageIndex = if (urls.size > 1) currentIdx else 0
            post.selectedImageUrl = if (urls.size > 1) urls.getOrNull(currentIdx) else urls.firstOrNull()

            if (post.isLiked == 1) {
                // Already liked → just replay the burst animation, no unlike (X/Twitter behaviour)
                showDoubleTapHeart(tapX, tapY)
            } else {
                // Not liked yet → like it
                post.isLiked = 1
                if (post.likesCount != null) {
                    post.likesCount = (post.likesCount ?: 0).plus(1)
                    binding.likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                }
                LikeButtonSparkleHelper.animateLike(binding.likeImage, binding.likeSparkleView)
                actionListener?.onPostAction(post, PostClickAction.LIKE, adapterPosition, binding.likeImage)
                showDoubleTapHeart(tapX, tapY)
            }
        }

        fun bind(post: Post) {
            com.app.hihlo.utils.ViewCountHelper.markPostSeen(binding.root.context, post.id, post.user_id)
            with(binding) {
                // Reset caption visibility immediately to avoid recycled-view ghost gap
                captionContainer.visibility = View.GONE
                post.creatorDetail?.let {
                    userName.text = it.name
                    val timeStr = TimeUtils.getRelativeTime(post.created_at)
                    val locStr = "${it.city}, ${it.country}".trim().removePrefix(", ").removeSuffix(", ")
                    if (locStr.isNotEmpty() && locStr != "null, null" && locStr != "null") {
                        locationIcon.visibility = android.view.View.VISIBLE
                        userLocation.visibility = android.view.View.VISIBLE
                        userLocation.text = locStr
                    } else {
                        locationIcon.visibility = android.view.View.GONE
                        userLocation.visibility = android.view.View.GONE
                    }
                    if (timeStr.isNotEmpty()) {
                        timeIcon.visibility = android.view.View.VISIBLE
                        postTime.visibility = android.view.View.VISIBLE
                        postTime.text = timeStr
                    } else {
                        timeIcon.visibility = android.view.View.GONE
                        postTime.visibility = android.view.View.GONE
                    }
                    verifiedNameTick.isVisible = it.is_creator == 1
                }
                val user = Preferences.getCustomModelPreference<LoginResponse>(
                    root.context,
                    LOGIN_DATA
                )?.payload?.username
                if (post.creatorDetail?.username == user) {
                    followButtonLayout.isVisible = false
                } else {
                    if (post.is_follow != 1) {
                        followButtonLayout.isVisible = true
                        followButtonImage.setImageResource(R.drawable.ic_follow_user)
                    } else {
                        followButtonImage.setImageResource(R.drawable.ic_following_user)
                        followButtonLayout.isVisible = true
                    }
                }
                if (post.creatorDetail?.username == user) {
                    giftImage.isVisible = false
                } else {
                    giftImage.isVisible = true
                }
                Log.e("TAG", "IS FOLLOW: " + post.is_follow)
                when (post.creatorDetail?.user_live_status) {
                    "1" -> onlineStatusImage.setImageResource(R.drawable.online_status_green)
                    "2", "3" -> onlineStatusImage.setImageResource(R.drawable.offline_status_red)
                }
                // Avatar: low priority so post content images load first
                Glide.with(root.context)
                    .load(post.creatorDetail?.profile_image)
                    .override(120, 120)
                    .placeholder(R.drawable.profile_placeholder)
                    .error(R.drawable.profile_placeholder)
                    .priority(Priority.LOW)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .into(userImage)
                // Adjust height of postMediaContainer deterministically based on post_height_size
                val width = root.context.resources.displayMetrics.widthPixels
                val calculatedHeight = when (post.post_height_size) {
                    1 -> width          // 1:1
                    2 -> width * 5 / 4  // 4:5
                    3 -> width * 4 / 3  // 3:4
                    4 -> width * 3 / 4  // 4:3
                    else -> width       // default to 1:1
                }
                val mediaLp = postMediaContainer.layoutParams
                if (mediaLp.height != calculatedHeight) {
                    mediaLp.height = calculatedHeight
                    postMediaContainer.layoutParams = mediaLp
                }

                // Multi-image carousel support
//                val imageUrls = post.asset_url?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
//                if (imageUrls.size > 1) {
//                    // Multiple images: show ViewPager2 carousel
//                    postImage.visibility = View.GONE
//                    postViewPager.visibility = View.VISIBLE
//                    postViewPager.offscreenPageLimit = 2
//                    postImageCounter.visibility = View.VISIBLE
//                    postDotIndicator.visibility = View.VISIBLE
//                    val carouselAdapter = FeedCarouselAdapter(imageUrls) { tapX, tapY ->
//                        toggleDoubleTapLike(tapX, tapY)
//                    }
//                    postViewPager.adapter = carouselAdapter
//                    postImageCounter.text = "1/${imageUrls.size}"
//
//                    postDotIndicator.attachToPager(postViewPager)
//                    val oldCallback = postViewPager.getTag(com.app.hihlo.R.id.postViewPager) as? androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
//                    if (oldCallback != null) postViewPager.unregisterOnPageChangeCallback(oldCallback)
//                    val newCallback = object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
//                        override fun onPageSelected(p: Int) {
//                            postImageCounter.text = "${p+1}/${imageUrls.size}"
//                        }
//                    }
//                    postViewPager.registerOnPageChangeCallback(newCallback)
//                    postViewPager.setTag(com.app.hihlo.R.id.postViewPager, newCallback)
//                } else {
//                    // Single image
//                    postViewPager.visibility = View.GONE
//                    postImageCounter.visibility = View.GONE
//                    postDotIndicator.visibility = View.GONE
//                    postImage.visibility = View.VISIBLE
//                    val rawImgUrl = imageUrls.firstOrNull() ?: post.thumbnail ?: post.asset_url
//                    val imgUrl = if (!rawImgUrl.isNullOrEmpty() && !rawImgUrl.startsWith("http://") && !rawImgUrl.startsWith("https://")) {
//                        "https://$rawImgUrl"
//                    } else {
//                        rawImgUrl
//                    }
//                    val placeholderDrawable = root.context.createPinkProgressDrawable(36f)
//                    Glide.with(root.context)
//                        .load(imgUrl)
//                        .override(width, calculatedHeight)
////                        .placeholder(placeholderDrawable)
//                        .transition(com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade(150))
//                        .error(R.drawable.app_logo)
//                        .priority(Priority.HIGH)
//                        .diskCacheStrategy(DiskCacheStrategy.ALL)
//                        .fitCenter()
//                        .into(postImage)
//                }

                // Media handling
                val assetType = post.asset_type?.uppercase()
                val mediaUrls = post.asset_url
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?: emptyList()

                if (assetType == "V") {
                    // Video post
                    postImage.visibility = View.GONE
                    postViewPager.visibility = View.GONE
                    postImageCounter.visibility = View.GONE
                    postDotIndicator.visibility = View.GONE
                    postVideo.visibility = View.VISIBLE
                    videoMuteButton.visibility = View.VISIBLE

                    setupVideo(post)

                } else {
                    // Image post
                    postVideo.visibility = View.GONE
                    videoMuteButton.visibility = View.GONE

                    if (mediaUrls.size > 1) {
                        // Multiple images
                        postImage.visibility = View.GONE
                        postViewPager.visibility = View.VISIBLE
                        postViewPager.offscreenPageLimit = 2
                        postImageCounter.visibility = View.VISIBLE
                        postDotIndicator.visibility = View.VISIBLE

                        val carouselAdapter = FeedCarouselAdapter(mediaUrls) { tapX, tapY ->
                            toggleDoubleTapLike(tapX, tapY)
                        }

                        postViewPager.adapter = carouselAdapter
                        postImageCounter.text = "1/${mediaUrls.size}"

                        postDotIndicator.attachToPager(postViewPager)

                        val oldCallback = postViewPager.getTag(com.app.hihlo.R.id.postViewPager) as? androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback

                        if (oldCallback != null) {
                            postViewPager.unregisterOnPageChangeCallback(oldCallback)
                        }

                        val newCallback = object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                                override fun onPageSelected(p: Int) {
                                    postImageCounter.text = "${p + 1}/${mediaUrls.size}"
                                }
                            }

                        postViewPager.registerOnPageChangeCallback(newCallback)
                        postViewPager.setTag(com.app.hihlo.R.id.postViewPager, newCallback)
                    } else {
                        // Single image
                        postViewPager.visibility = View.GONE
                        postImageCounter.visibility = View.GONE
                        postDotIndicator.visibility = View.GONE
                        postImage.visibility = View.VISIBLE

                        val rawImgUrl =
                            mediaUrls.firstOrNull() ?: post.thumbnail ?: post.asset_url

                        val imgUrl = if (!rawImgUrl.isNullOrEmpty() && !rawImgUrl.startsWith("http://") && !rawImgUrl.startsWith("https://")) {
                                "https://$rawImgUrl"
                            } else {
                                rawImgUrl
                            }

                        Glide.with(root.context)
                            .load(imgUrl)
                            .override(width, calculatedHeight)
                            .transition(
                                com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
                                    .withCrossFade(150)
                            )
                            .error(R.drawable.app_logo)
                            .priority(Priority.HIGH)
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .fitCenter()
                            .into(postImage)
                    }
                }


                val story = storiesList.find { story -> story.user_id == post.user_id }
                userImageCardView.background =
                    if (post.creatorDetail?.isStoryUploaded == 1) {
                        userImageCardView.setPadding(4.toPx(root.context), 4.toPx(root.context), 4.toPx(root.context), 4.toPx(root.context))
                        if (story != null && story.is_seen == 0) {
                            root.context.resources.getDrawable(R.drawable.gredient_circle, null)
                        } else {
                            root.context.resources.getDrawable(
                                R.drawable.gredient_circle_black,
                                null
                            )
                        }
                    } else {
                        userImageCardView.setPadding(0, 0, 0, 0)
                        root.context.resources.getDrawable(
                            R.drawable.gredient_circle_transparent,
                            null
                        )
                    }
                likesCount.text = RTVariable.formatCount(post.likesCount ?: 0)
                commentsCount.text = RTVariable.formatCount(post.commentsCount ?: 0)
                if (post.isLiked == 1) {
                    likeImage.setImageResource(R.drawable.ic_heart_filled_pink)
                } else {
                    likeImage.setImageResource(R.drawable.ic_heart_outline_white)
                }
                likeImage.drawable?.mutate()?.alpha = 255
                likeImage.alpha = 1f
                if (!post.caption?.trim().isNullOrEmpty()) {
                    val fullText = post.caption
                    binding.captionCollapsed.text = fullText
                    binding.captionCollapsed.maxLines = 1
                    binding.captionCollapsed.ellipsize = TextUtils.TruncateAt.END
                    binding.captionCollapsed.visibility = View.VISIBLE
                    binding.captionExpanded.visibility = View.GONE
                    binding.moreLessText.visibility = View.GONE
                    binding.moreLessText.text = "More"
                    binding.captionContainer.visibility = View.VISIBLE
                    // The topMargin of postMediaContainer will remain as specified in XML (20dp).
                    binding.captionCollapsed.post {
                        val layout = binding.captionCollapsed.layout
                        if (layout != null) {
                            val isTruncated =
                                layout.lineCount > 1 || (layout.lineCount == 1 && layout.getEllipsisCount(
                                    0
                                ) > 0)
                            binding.moreLessText.visibility =
                                if (isTruncated) View.VISIBLE else View.GONE
                        }
                    }
                    binding.moreLessText.setOnClickListener {
                        binding.captionCollapsed.visibility = View.GONE
                        binding.moreLessText.visibility = View.GONE
                        binding.captionExpanded.visibility = View.VISIBLE
                        val spannable = SpannableStringBuilder(fullText)
                        val lessText = " Less"
                        spannable.append(lessText)
                        val typeface = ResourcesCompat.getFont(
                            binding.root.context,
                            R.font.manrope_bold
                        )
                        typeface?.let {
                            spannable.setSpan(
                                CustomTypefaceSpan(it),
                                fullText.length,
                                spannable.length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }
                        val clickableSpan = object : ClickableSpan() {
                            override fun onClick(widget: View) {
                                binding.captionExpanded.visibility = View.GONE
                                binding.captionCollapsed.visibility = View.VISIBLE
                                binding.moreLessText.visibility = View.VISIBLE
                            }

                            override fun updateDrawState(ds: TextPaint) {
                                super.updateDrawState(ds)
                                ds.isUnderlineText = false
                                ds.color = binding.root.context.getColor(R.color.theme)
                                ds.bgColor = 0
                            }
                        }
                        spannable.setSpan(
                            clickableSpan,
                            fullText.length,
                            spannable.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        binding.captionExpanded.text = spannable
                        binding.captionExpanded.movementMethod = LinkMovementMethod.getInstance()
                    }
                    binding.captionExpanded.setOnClickListener {
                        binding.captionExpanded.visibility = View.GONE
                        binding.captionCollapsed.visibility = View.VISIBLE
                        binding.moreLessText.visibility = View.VISIBLE
                    }
                } else {
                    binding.captionCollapsed.text = ""
                    binding.captionExpanded.text = ""
                    binding.moreLessText.visibility = View.GONE
                    // hide caption area
                    binding.captionContainer.visibility = View.GONE
                }

            }
        }

        /** Plays the X-style heart burst at the exact tap position. */
        fun showDoubleTapHeart(tapX: Float = -1f, tapY: Float = -1f) {
            binding.likeAnimationView.playAt(
                if (tapX >= 0f) tapX else binding.likeAnimationView.width / 2f,
                if (tapY >= 0f) tapY else binding.likeAnimationView.height / 2f
            )
        }

        fun updateStoryUI(post: Post) {

            val context = binding.root.context

            val story = storiesList.find { it.user_id == post.user_id }

            binding.userImageCardView.background =
                if (post.creatorDetail?.isStoryUploaded == 1) {
                    binding.userImageCardView.setPadding(4.toPx(context), 4.toPx(context), 4.toPx(context), 4.toPx(context))
                    if (story != null && story.is_seen == 0) {
                        context.getDrawable(R.drawable.gredient_circle)
                    } else {
                        context.getDrawable(R.drawable.gredient_circle_black)
                    }
                } else {
                    binding.userImageCardView.setPadding(0, 0, 0, 0)
                    context.getDrawable(R.drawable.gredient_circle_transparent)
                }
        }
    }


    class CustomTypefaceSpan(private val typeface: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) {
            apply(tp)
        }

        override fun updateMeasureState(tp: TextPaint) {
            apply(tp)
        }

        private fun apply(paint: TextPaint) {
            paint.typeface = typeface
            paint.flags = paint.flags or Paint.SUBPIXEL_TEXT_FLAG
        }
    }
}