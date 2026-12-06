/*
 * Copyright 2024 Patrik Karlström <patrik@trixon.se>.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package se.trixon.nbrsync.ui.editor;

import java.util.ResourceBundle;
import java.util.function.Predicate;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TabPane.TabClosingPolicy;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import org.apache.commons.lang3.Strings;
import org.controlsfx.validation.ValidationSupport;
import org.controlsfx.validation.Validator;
import org.openide.DialogDescriptor;
import org.openide.NotificationLineSupport;
import org.openide.util.NbBundle;
import se.trixon.almond.assets.dictionaries.Dict;
import se.trixon.almond.fx.FxHelper;
import se.trixon.nbrsync.core.BaseItem;
import se.trixon.nbrsync.core.BaseManager;
import se.trixon.nbrsync.core.ExecuteItem;
import se.trixon.nbrsync.core.StorageManager;

/**
 *
 * @author Patrik Karlström <patrik@trixon.se>
 */
public abstract class BaseEditor<T extends BaseItem> extends BorderPane {

    protected ResourceBundle mBundle = NbBundle.getBundle(BaseEditor.class);
    protected DialogDescriptor mDialogDescriptor;
    protected EnvironmentTab mEnvironmentTab = new EnvironmentTab();
    protected ReminderTab mReminderTab = new ReminderTab();
    protected BaseManager<T> mManager;
    protected NotificationLineSupport mNotificationLineSupport;
    protected final ValidationSupport mValidationSupport = new ValidationSupport();
    private final TextField mDescTextField = new TextField();
    private final GridPane mGridPane = new GridPane(FxHelper.getUIScaled(8), 0);
    private T mItem;
    private final TextField mNameTextField = new TextField();
    private final TabPane mTabPane = new TabPane();

    public BaseEditor(BaseManager<T> manager) {
        mManager = manager;
        createUI();
        initValidation();
    }

    public abstract void cancel();

    public GridPane getGridPane() {
        return mGridPane;
    }

    public TabPane getTabPane() {
        return mTabPane;
    }

    public void load(T item, DialogDescriptor dialogDescriptor) {
        getTabPane().getSelectionModel().selectFirst();

        mItem = item;
        mDialogDescriptor = dialogDescriptor;
        mNameTextField.setText(item.getName());
        mDescTextField.setText(item.getDescription());
        mValidationSupport.revalidate();
        mNameTextField.requestFocus();
    }

    public T save() {
        mItem.setName(mNameTextField.getText());
        mItem.setDescription(mDescTextField.getText());

        StorageManager.save();

        return mItem;
    }

    public void save(ExecuteItem item, RunSectionPane runSectionPane) {
        item.setEnabled(runSectionPane.isEnabled());
        item.setHaltOnError(runSectionPane.isHaltOnError());
        item.setCommand(runSectionPane.getCommand());
    }

    void setNotificationLineSupport(NotificationLineSupport notificationLineSupport) {
        mNotificationLineSupport = notificationLineSupport;
    }

    private void createUI() {
        var nameLabel = new Label(Dict.NAME.toString());
        var descLabel = new Label(Dict.DESCRIPTION.toString());
        mGridPane.addColumn(0, nameLabel, mNameTextField);
        mGridPane.addColumn(1, descLabel, mDescTextField);
        FxHelper.autoSizeColumn(mGridPane, 2);
        setTop(mGridPane);
        setCenter(mTabPane);

        mTabPane.setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
        FxHelper.setPadding(FxHelper.getUIScaledInsets(8, 0, 0, 0), descLabel, mTabPane);
    }

    private void initValidation() {
        mValidationSupport.validationResultProperty().addListener((p, o, n) -> {
            mDialogDescriptor.setValid(!mValidationSupport.isInvalid());
        });

        mValidationSupport.initInitialDecoration();

        final String textRequired = "Text is required";
        final String textUnique = "Text has to be unique";

        Predicate<String> uniqueNamePredicate = (Predicate<String>) s -> {
            var newName = mNameTextField.getText();
            if (!mManager.exists(newName)) {
                return true;
            } else {
                return Strings.CI.equals(newName, mItem.getName());
            }
        };

        Platform.runLater(() -> {
            mValidationSupport.registerValidator(mNameTextField, true, Validator.combine(
                    Validator.createEmptyValidator(textRequired),
                    Validator.createPredicateValidator(uniqueNamePredicate, textUnique)
            ));

            mValidationSupport.validationResultProperty().addListener((p, o, n) -> {
                mDialogDescriptor.setValid(!mValidationSupport.isInvalid() && !FxHelper.isFocusedNodeOfType(getGridPane().getScene(), TextArea.class));
            });

            ChangeListener<Boolean> focusListener = (p, o, n) -> {
                mValidationSupport.revalidate();

                if (FxHelper.isFocusedNodeOfType(getGridPane().getScene(), TextArea.class)) {
                    mNotificationLineSupport.setInformationMessage(Dict.Dialog.OTHER_LEAVE_TEXT_AREA.toString());
                } else {
                    mNotificationLineSupport.clearMessages();
                }
            };

            mEnvironmentTab.getTextArea().focusedProperty().addListener(focusListener);
            mReminderTab.getTextArea().focusedProperty().addListener(focusListener);

        });
    }
}
