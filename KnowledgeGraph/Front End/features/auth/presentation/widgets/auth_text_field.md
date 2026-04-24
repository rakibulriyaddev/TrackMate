---
title: auth_text_field.dart
type: file
dart_path: lib/features/auth/presentation/widgets/auth_text_field.dart
---

# auth_text_field.dart

## Purpose

Reusable `TextFormField` styled for auth screens. Automatically picks the prefix icon based on field type and supports password obscuring, autofill hints, and form submission via keyboard.

## Key Class

**`AuthTextField`** (`StatelessWidget`)

## Props

| Prop | Default | Description |
|------|---------|-------------|
| `controller` | required | `TextEditingController` |
| `label` | required | Field label text |
| `hint` | null | Optional hint |
| `obscureText` | `false` | Toggle for password fields |
| `keyboardType` | `TextInputType.text` | |
| `textInputAction` | `TextInputAction.next` | |
| `validator` | null | `FormField` validator function |
| `onSubmitted` | null | Callback on keyboard submit |
| `autofillHints` | null | iOS/Android autofill integration |

## Icon Selection

- `obscureText == true` → `Icons.lock_outline`
- `keyboardType == emailAddress` → `Icons.email_outlined`
- Otherwise → `Icons.person_outline`

## Dependencies

- Used by [[../screens/login_screen]] and [[../screens/register_screen]]
