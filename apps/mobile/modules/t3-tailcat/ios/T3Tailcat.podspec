Pod::Spec.new do |s|
  s.name = 'T3Tailcat'
  s.version = '0.0.0'
  s.summary = 'Native account-free Tailcat TCP transport for T3 Code.'
  s.author = 'T3 Tools'
  s.homepage = 'https://github.com/t3tools/t3code'
  s.license = { :type => 'MIT' }
  s.platform = :ios, '18.0'
  s.source = { :path => '.' }
  s.static_framework = true
  s.dependency 'ExpoModulesCore'
  s.source_files = '*.swift'
  s.vendored_frameworks = 'Frameworks/Tailcat.xcframework'
  s.frameworks = 'Security', 'SystemConfiguration', 'CoreFoundation', 'Network', 'CoreServices', 'Foundation'
  s.libraries = 'resolv'
  unless File.directory?(File.join(__dir__, 'Frameworks/Tailcat.xcframework'))
    raise 'Missing Tailcat.xcframework. Run: node scripts/build-tailcat.ts --target ios'
  end
end
