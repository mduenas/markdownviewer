#!/usr/bin/env ruby
# Adds the ShareExtension target to the Xcode project using the xcodeproj gem.
# Run once from the repo root: ruby scripts/add_share_extension.rb

require 'xcodeproj'

PROJECT_PATH    = File.expand_path('../iosApp/iosApp.xcodeproj', __dir__)
TEAM_ID         = 'A8AAE5A4T6'
BUNDLE_PREFIX   = 'com.markduenas.markdownviewer'
EXT_NAME        = 'ShareExtension'
EXT_BUNDLE_ID   = "#{BUNDLE_PREFIX}.#{EXT_NAME}"
MAIN_TARGET     = 'iosApp'
EXT_DIR         = File.expand_path('../iosApp/ShareExtension', __dir__)

project = Xcodeproj::Project.open(PROJECT_PATH)

# --- Guard: don't add twice ---
if project.targets.any? { |t| t.name == EXT_NAME }
  puts "#{EXT_NAME} target already exists — nothing to do."
  exit 0
end

main_target = project.targets.find { |t| t.name == MAIN_TARGET }
abort "Main target '#{MAIN_TARGET}' not found" unless main_target

# --- Create the extension target ---
ext_target = project.new_target(
  :app_extension,
  EXT_NAME,
  :ios,
  '14.0',
  project.frameworks_group,
  :swift
)

# --- Build settings ---
['Debug', 'Release'].each do |config_name|
  config = ext_target.build_configuration_list[config_name]
  config.build_settings.merge!(
    'PRODUCT_NAME'                    => EXT_NAME,
    'PRODUCT_BUNDLE_IDENTIFIER'       => EXT_BUNDLE_ID,
    'DEVELOPMENT_TEAM'                => TEAM_ID,
    'SWIFT_VERSION'                   => '5.0',
    'IPHONEOS_DEPLOYMENT_TARGET'      => '14.0',
    'CODE_SIGN_STYLE'                 => 'Automatic',
    'CODE_SIGN_ENTITLEMENTS'          => "ShareExtension/ShareExtension.entitlements",
    'INFOPLIST_FILE'                  => "ShareExtension/Info.plist",
    'SKIP_INSTALL'                    => 'YES',
  )
end

# --- Add entitlements to main target ---
['Debug', 'Release'].each do |config_name|
  config = main_target.build_configuration_list[config_name]
  config.build_settings['CODE_SIGN_ENTITLEMENTS'] = 'iosApp/iosApp.entitlements'
end

# --- Add source files to project group ---
ext_group = project.main_group.find_subpath(EXT_NAME, true)
ext_group.set_source_tree('<group>')
ext_group.set_path(EXT_NAME)

swift_file = ext_group.new_file('ShareViewController.swift')
plist_file = ext_group.new_file('Info.plist')
ent_file   = ext_group.new_file('ShareExtension.entitlements')

# --- Add files to build phases ---
ext_target.source_build_phase.add_file_reference(swift_file)
ext_target.resources_build_phase.add_file_reference(plist_file)

# --- Embed extension in main target ---
embed_phase = main_target.build_phases.find { |p| p.is_a?(Xcodeproj::Project::Object::PBXCopyFilesBuildPhase) && p.name == 'Embed Foundation Extensions' }
unless embed_phase
  embed_phase = project.new(Xcodeproj::Project::Object::PBXCopyFilesBuildPhase)
  embed_phase.name = 'Embed Foundation Extensions'
  embed_phase.symbol_dst_subfolder_spec = :plug_ins
  main_target.build_phases << embed_phase
end

ext_build_file = project.new(Xcodeproj::Project::Object::PBXBuildFile)
ext_build_file.file_ref = ext_target.product_reference
ext_build_file.settings = { 'ATTRIBUTES' => ['RemoveHeadersOnCopy'] }
embed_phase.files << ext_build_file

# --- Add target dependency so main app builds extension first ---
dep = project.new(Xcodeproj::Project::Object::PBXTargetDependency)
proxy = project.new(Xcodeproj::Project::Object::PBXContainerItemProxy)
proxy.container_portal = project.root_object.uuid
proxy.proxy_type = '1'
proxy.remote_global_id_string = ext_target.uuid
proxy.remote_info = EXT_NAME
dep.target = ext_target
dep.target_proxy = proxy
main_target.dependencies << dep

project.save

puts "Done. #{EXT_NAME} target added to #{PROJECT_PATH}"
puts "Next: open Xcode, select the #{EXT_NAME} target → Signing & Capabilities → add App Groups capability with 'group.#{BUNDLE_PREFIX}'."
puts "Do the same for the #{MAIN_TARGET} target."
