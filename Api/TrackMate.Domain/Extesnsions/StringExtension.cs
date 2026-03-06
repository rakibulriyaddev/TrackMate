using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;
using System.Globalization;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Xml;

namespace TrackMate.Domain.Extesnsions
{
    public static class StringExtension
    {
        public static string ToVariableName(this string name)
        {
            var tokens = Regex.Matches(name, @"([A-Za-z0-9_]+)").Cast<Match>().Select(m => m.Groups[1].Value).Where(o => string.IsNullOrEmpty(o) == false);
            return tokens.Aggregate(string.Empty, (current, token) => current + token.Substring(0, 1).ToUpper() + token.Substring(1, token.Length - 1));
        }

        public static string ToId(this string source)
        {
            if (string.IsNullOrEmpty(source))
            {
                return source;
            }
            return source.ToVariableName().ToLower();
        }
        public static byte[] GetBytes(this string str)
        {
            byte[] bytes = new byte[str.Length * sizeof(char)];
            Buffer.BlockCopy(str.ToCharArray(), 0, bytes, 0, bytes.Length);
            return bytes;
        }
        public static string ToCommaSeparatedString(this IEnumerable<string> codes)
        {
            return ToDelemetedString(codes, ",");
        }
        public static string ToCommaSeparatedStringWithSpaceAfetrComma(this IEnumerable<string> codes)
        {
            return ToDelemetedString(codes, ", "); // Don't remove the space
        }
        public static string ToSemicolonSeparatedString(this IEnumerable<string> codes)
        {
            return ToDelemetedString(codes, "; "); //Note: Don't remove the space
        }
        public static List<string> FromCommaSeparatedStringToList(this string source)
        {
            var list = new List<string>();
            if (string.IsNullOrWhiteSpace(source)) return list;
            list.AddRange(source.Split(',').Select(split => split.Trim()));
            return list;
        }

        public static string ToDelemetedString(this IEnumerable<string> codes, string delemeter)
        {
            var itemsCode = string.Empty;
            foreach (var code in codes)
            {
                if (string.IsNullOrEmpty(itemsCode))
                {
                    itemsCode = code;
                }
                else
                {
                    itemsCode += delemeter + code;
                }
            }
            return itemsCode;
        }

        public static bool IsEqual(this string source, string compare)
        {
            if (string.IsNullOrEmpty(source) && string.IsNullOrEmpty(compare)) return true;
            if (string.IsNullOrEmpty(source) || string.IsNullOrEmpty(compare)) return false;
            if (source.Trim().ToLower().Equals(compare.Trim().ToLower())) return true;

            return false;
        }

        public static bool IsPlaceholder(this string str)
        {
            if (string.IsNullOrEmpty(str)) return false;

            return str.Length > 2 && str[0] == '[' && str[^1] == ']';
        }

        public static string GetPlaceholderKey(this string str)
        {
            if (str.IsPlaceholder() is false)
                throw new Exception($"String {str} is not a Placeholder");

            return str.Substring(1, str.Length - 2);
        }
        public static bool IsNumber(this string source)
        {
            if (source.IsInt16() || source.IsInt32() || source.IsInt64())
                return true;

            return false;
        }
        public static bool IsDouble(this string source)
        {
            double result;
            if (double.TryParse(source, out result))
            {
                return true;
            }

            return false;
        }

        public static bool IsDateTime(this string source)
        {
            DateTime result;
            if (DateTime.TryParse(source, out result))
            {
                return true;
            }

            return false;
        }
        public static bool IsBoolean(this string source)
        {
            bool result;
            if (bool.TryParse(source, out result))
            {
                return result;
            }
            var boolValues = new List<string>() { "yes", "no", "true", "false", "" };
            if (boolValues.Contains(source.ToLower()))
            {
                return true;
            }

            return false;
        }

        public static bool IsInt32(this string source)
        {
            Int32 result;
            if (Int32.TryParse(source, out result))
            {
                return true;
            }

            return false;
        }

        public static bool IsInt16(this string source)
        {
            Int16 result;
            if (Int16.TryParse(source, out result))
            {
                return true;
            }

            return false;
        }
        public static bool IsInt64(this string source)
        {
            Int64 result;
            if (Int64.TryParse(source, out result))
            {
                return true;
            }

            return false;
        }
    }
}
