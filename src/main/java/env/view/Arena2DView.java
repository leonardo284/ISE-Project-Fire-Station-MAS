package env.view;

import env.model.Arena2DModel;

public interface Arena2DView {
    /** Returns the model displayed by the view. */
    Arena2DModel getModel();

    /** Refreshes the view after a model update. */
    void notifyModelChanged();
}