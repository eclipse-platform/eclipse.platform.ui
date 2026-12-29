# 4. Preference pages as elements of the application model

How a bundle contributes a preference page to an application that is defined by the E4 application model.
This decision covers the mechanism of the contribution, not the look of the preference dialog.

## Status

Accepted.

## Context

Preference pages can only be contributed declaratively through the `org.eclipse.ui.preferencePages` extension point.
The `PreferenceManager` that backs the preference dialog is already looked up through the E4 context, but only the extension point fills it.
E4 applications and plug-ins therefore need an addon that injects the `PreferenceManager` and registers pages programmatically, as described in [issue #1917](https://github.com/eclipse-platform/eclipse.platform.ui/issues/1917).
Such pages cannot be targeted at a specific application, and cannot be created through dependency injection unless each contributor wires that itself.

## Decision

Preference pages are `PreferencePageDescriptor` elements in the `preferencePages` list of the `Application`, contributed by model fragments.
A descriptor is a `Contribution` and a `UILabel`, so it has a contribution URI, a label, an icon and localization, and has a `category` holding the id of the parent page.

The page is an object created through injection from the contribution URI.
The application model is independent of the UI toolkit, so the model does not prescribe its type: the part of the application that shows the preferences defines it.
For the Eclipse workbench it is a plain JFace `IPreferencePage`, without a need for `IWorkbenchPreferencePage`.
A pure RCP application can define its own concept of a preference page, also for another UI toolkit than SWT.
The model is the extension mechanism for E4 applications, which gives application targeting and dependency injection that a registry based contribution cannot provide.

`category` is a string, as `PartDescriptor#category` is.
The model has no hierarchical category concept to reuse: `commands.Category` is a flat grouping.
Pages are not nested as model children, because a fragment must be able to add a page below a page that is contributed elsewhere, for example by the extension point.

The element lives in the root package of the model next to `Addon`.
`descriptor.basic` is bound to `PartDescriptor`, and the other packages hold commands and the elements of the window tree.

### Alternatives

**A new extension point without workbench dependencies.**
It would be a copy of `org.eclipse.ui.preferencePages` with the implementation moved down.
It avoids a model change, but contributions cannot be targeted at one application and cannot use dependency injection, and the page keywords of the existing extension point would need an equivalent first.

**Registration by an addon or a context function.**
This works today, for example with the `PreferenceManager` injected into an addon.
It is imperative, not visible in the model editor, and every contributor repeats the wiring.

## Consequences

- E4 applications and plug-ins contribute preference pages declaratively and independent of `org.eclipse.ui`.
- The model API grows by `MPreferencePageDescriptor` and `MApplication#getPreferencePages()`.
- The model editor needs to know the new element.
- Page keywords of the extension point have no equivalent yet and can be added as an optional property.
- The `PreferenceManager` has to read both sources and merge categories across them.

## Related

- Issue <https://github.com/eclipse-platform/eclipse.platform.ui/issues/1917>
- [docs/PreferencePages.md](../PreferencePages.md)
- `UIElements.ecore` in `org.eclipse.e4.ui.model.workbench`
