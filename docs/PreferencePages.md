# Preference Pages in the E4 Application Model

Preference pages are contributed to the preferences of an application as `PreferencePageDescriptor` elements of the E4 application model.
This works without the `org.eclipse.ui.preferencePages` extension point and without a dependency on `org.eclipse.ui`.
Pages from both mechanisms appear in the same preference dialog.

## Contributing a Page

1. Create a [model fragment](Eclipse4_Model.md#model-fragments) for the `Application`.
2. Add a `PreferencePageDescriptor` to the `Preference Pages` of the application.
3. Set its properties.

| Property           | Description                                                                             |
| ------------------ | --------------------------------------------------------------------------------------- |
| `Element Id`       | Identifies the page, other pages refer to it as their category.                         |
| `Label`            | The title of the page, can be localized.                                                |
| `Icon URI`         | Optional icon of the page.                                                              |
| `Contribution URI` | The class of the page, for example `bundleclass://my.bundle/my.bundle.MyPage`.          |
| `Category`         | The id of the parent page, or a `/` separated path of ids. Empty for a top level page.  |

## The Page Class

The application model is independent of the UI toolkit, so it does not prescribe the type of the page.
The object is created through dependency injection when it is needed, so it can use `@Inject`, `@Preference` and the services of the application context.
What the object has to be depends on the part of the application that shows the preferences.

* The Eclipse workbench (`Window > Preferences`) expects a JFace `org.eclipse.jface.preference.IPreferencePage`, for example a subclass of `PreferencePage`.
  It does not have to implement `IWorkbenchPreferencePage`.
* A pure RCP application that provides its own preference dialog, for example based on another toolkit, defines its own type and reads the descriptors from `MApplication#getPreferencePages()`.

Example for a page shown by the Eclipse workbench:

```java
public class MyPage extends PreferencePage {

	@Override
	protected Control createContents(Composite parent) {
		Label label = new Label(parent, SWT.NONE);
		label.setText("Hello E4 Preferences");
		return label;
	}
}
```

## Related

* [ADR 4: Preference pages as elements of the application model](adr/0004-preference-pages-in-application-model.md)
* [Eclipse 4 Model](Eclipse4_Model.md)
* Issue <https://github.com/eclipse-platform/eclipse.platform.ui/issues/1917>
