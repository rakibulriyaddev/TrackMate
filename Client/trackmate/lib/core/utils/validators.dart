/// Validation utilities for form fields.
class Validators {
  Validators._();

  static const int _minPasswordLength = 8;
  static const int _minUsernameLength = 3;

  static final RegExp _emailRegex = RegExp(
    r'^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$',
  );

  static final RegExp _passwordUppercase = RegExp(r'[A-Z]');
  static final RegExp _passwordLowercase = RegExp(r'[a-z]');
  static final RegExp _passwordDigit = RegExp(r'[0-9]');
  static final RegExp _passwordSpecial = RegExp(
    r'[!@#$%^&*(),.?":{}|<>\-_=+\[\]\\\/~`]',
  );

  /// Returns null if valid, error message if invalid.
  static String? isValidEmail(String? value) {
    if (value == null || value.isEmpty) {
      return 'Email is required';
    }
    if (!_emailRegex.hasMatch(value)) {
      return 'Enter a valid email address';
    }
    return null;
  }

  /// Returns null if valid, error message if invalid.
  static String? isValidPassword(String? value) {
    if (value == null || value.isEmpty) return 'Password is required';
    if (value.length < _minPasswordLength) {
      return 'Password must be at least $_minPasswordLength characters';
    }
    if (!_passwordUppercase.hasMatch(value)) {
      return 'Password must contain at least 1 uppercase letter';
    }
    if (!_passwordLowercase.hasMatch(value)) {
      return 'Password must contain at least 1 lowercase letter';
    }
    if (!_passwordDigit.hasMatch(value)) {
      return 'Password must contain at least 1 number';
    }
    if (!_passwordSpecial.hasMatch(value)) {
      return 'Password must contain at least 1 special character';
    }
    return null;
  }

  /// Returns null if valid, error message if invalid.
  static String? isValidUsername(String? value) {
    if (value == null || value.isEmpty) {
      return 'Username is required';
    }
    if (value.length < _minUsernameLength) {
      return 'Username must be at least $_minUsernameLength characters';
    }
    if (!RegExp(r'^[a-zA-Z0-9_]+$').hasMatch(value)) {
      return 'Username can only contain letters, numbers, and underscores';
    }
    return null;
  }

  /// Returns null if valid, error message if invalid.
  static String? isValidName(String? value) {
    if (value == null || value.isEmpty) {
      return 'Name is required';
    }
    if (value.length < 2) {
      return 'Name must be at least 2 characters';
    }
    return null;
  }
}
