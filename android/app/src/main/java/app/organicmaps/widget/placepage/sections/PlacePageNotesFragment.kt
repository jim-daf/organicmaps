package app.organicmaps.widget.placepage.sections

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import app.organicmaps.R
import app.organicmaps.util.Utils
import app.organicmaps.widget.placepage.PlacePageViewModel

class PlacePageNotesFragment :
    Fragment(),
    View.OnLongClickListener {
    private lateinit var viewModel: PlacePageViewModel

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        viewModel = ViewModelProvider(requireActivity())[PlacePageViewModel::class.java]
        return inflater.inflate(R.layout.place_page_notes_fragment, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val widget = view as ExpandableNotesView
        widget.setNotesLongClickListener(this)

        viewModel.mapObject.observe(viewLifecycleOwner) { mapObject ->
            if (mapObject != null) widget.setNotes(mapObject.description)
        }
    }

    override fun onDestroyView() {
        (view as? ExpandableNotesView)?.releaseWebView()
        super.onDestroyView()
    }

    override fun onLongClick(v: View): Boolean {
        val text = (v as? TextView)?.text?.toString() ?: return false

        val ctx = requireContext()
        Utils.copyTextToClipboard(ctx, text)

        val keyguardManager = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || keyguardManager.isDeviceLocked) {
            Utils.showSnackbarAbove(
                v.rootView.findViewById(R.id.pp_buttons_layout),
                v,
                ctx.getString(R.string.copied_to_clipboard, text),
            )
        }
        return true
    }
}
