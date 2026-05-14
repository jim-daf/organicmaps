extension UIFont {
  static func systemFont(ofSize fontSize: CGFloat, dynamic: Bool = true) -> UIFont {
    let font = systemFont(ofSize: fontSize)
    return dynamic ? font.dynamic : font
  }

  static func systemFont(ofSize fontSize: CGFloat, weight: UIFont.Weight, dynamic: Bool = true) -> UIFont {
    let font = systemFont(ofSize: fontSize, weight: weight)
    return dynamic ? font.dynamic : font
  }

  static func italicSystemFont(ofSize fontSize: CGFloat, dynamic: Bool = true) -> UIFont {
    let font = italicSystemFont(ofSize: fontSize)
    return dynamic ? font.dynamic : font
  }

  static func emojiFont(ofSize fontSize: CGFloat, weight: UIFont.Weight, dynamic: Bool = true) -> UIFont {
    guard let emojiFont = UIFont(name: "OrganicMapsEmoji", size: fontSize) else {
      return systemFont(ofSize: fontSize, weight: weight, dynamic: dynamic)
    }
    let fallbackFont = systemFont(ofSize: fontSize, weight: weight, dynamic: false)
    let cascadeDescriptor = emojiFont.fontDescriptor.addingAttributes([
      .cascadeList: [fallbackFont.fontDescriptor],
    ])
    let customFont = UIFont(descriptor: cascadeDescriptor, size: fontSize)
    guard dynamic else {
      return customFont
    }
    return UIFontMetrics(forTextStyle: .largeTitle).scaledFont(for: customFont)
  }

  private var dynamic: UIFont {
    UIFontMetrics(forTextStyle: bestStyle).scaledFont(for: self)
  }

  private var bestStyle: UIFont.TextStyle {
    switch pointSize {
    case ...11:
      return .caption2
    case 12:
      return .caption1
    case 13 ... 14:
      return .footnote
    case 15:
      return .subheadline
    case 16:
      return .callout
    case 17:
      return .body
    case 18 ... 20:
      return .title3
    case 21 ... 22:
      return .title2
    case 23 ... 28:
      return .title1
    default:
      return .largeTitle
    }
  }
}
