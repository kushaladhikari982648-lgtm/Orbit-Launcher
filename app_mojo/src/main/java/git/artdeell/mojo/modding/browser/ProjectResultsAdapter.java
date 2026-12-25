package git.artdeell.mojo.modding.browser;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import java.util.List;

import git.artdeell.mojo.R;

public class ProjectResultsAdapter extends ArrayAdapter<ProjectResultsAdapter.Project> {
    public static class Project {
        public final String id, title, description, iconUrl;
        public Project(String id, String title, String description, String iconUrl) {
            this.id = id; this.title = title; this.description = description; this.iconUrl = iconUrl;
        }
    }

    public ProjectResultsAdapter(Context context, List<Project> projects) {
        super(context, 0, projects);
    }

    @NonNull @Override
    public View getView(int position, View recycled, @NonNull ViewGroup parent) {
        View row = recycled == null ? LayoutInflater.from(getContext()).inflate(R.layout.item_download_project, parent, false) : recycled;
        Project project = getItem(position);
        if (project == null) return row;
        ((TextView) row.findViewById(R.id.download_project_name)).setText(project.title);
        ((TextView) row.findViewById(R.id.download_project_description)).setText(project.description);
        ProjectIconLoader.load((ImageView) row.findViewById(R.id.download_project_icon), project.iconUrl);
        return row;
    }
}
